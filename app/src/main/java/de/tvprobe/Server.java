package de.tvprobe;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;
import okhttp3.*;
import com.burgstaller.okhttp.digest.DigestAuthenticator;

final class Server {
    static class Problem extends IOException {
        private static final long serialVersionUID=1L;
        final boolean retryable;
        final int status;
        Problem(String text){this(text,false);}
        Problem(String text,boolean retryable){this(text,retryable,0);}
        Problem(String text,boolean retryable,int status){super(text);this.retryable=retryable;this.status=status;}
    }
    static Playback.Fault failureKind(Exception e){
        if(e instanceof Problem){
            Problem p=(Problem)e;
            if(p.status!=0)return Playback.http(p.status,true);
            return p.retryable?Playback.Fault.NETWORK:Playback.Fault.FINAL;
        }
        if(e instanceof javax.net.ssl.SSLException||e instanceof UnknownHostException)return Playback.Fault.FINAL;
        return e instanceof IOException?Playback.Fault.NETWORK:Playback.Fault.FINAL;
    }
    static final class Station {
        final String id,name;
        final Numbers number;
        final String icon,publicIcon,bouquet,dialCode;
        volatile String playlistLogo="";
        final List<String> tags=new ArrayList<>();
        private InternationalStations.Route route;
        synchronized InternationalStations.Route route(){
            if(route==null)route=new InternationalStations.Route(name);
            return route;
        }
        Station(JSONObject o) {
            id=o.optString("uuid",o.optString("key"));
            name=o.optString("name",o.optString("val","TV"));
            icon=Show.field(o,"icon");publicIcon=Show.field(o,"icon_public_url","icon_public");bouquet=Show.field(o,"bouquet");
            JSONArray t=o.optJSONArray("tags");
            if(t!=null)for(int j=0;j<t.length();j++)tags.add(t.optString(j));
            number=new Numbers(o.optString("number",""));
            dialCode=Dial.normalized(number.original);
        }
    }
    final Endpoint ep;
    final JSONObject cfg;
    final OkHttpClient client;
    final List<Station> stations=new ArrayList<>();
    final List<String> profiles=new ArrayList<>();
    final Nav nav=new Nav();
    final Map<String,Integer> index=new HashMap<>();
    final Map<String,String> dvrProfiles=new LinkedHashMap<>();
    volatile Map<String,List<Show>> guide=Collections.emptyMap();
    // Build the complete index off the UI thread, then publish one snapshot.
    private volatile TimerIndex timers=new TimerIndex(Collections.emptyList());
    static final class TimerIndex {
        final Map<String,Show> byId=new HashMap<>();
        final Map<String,List<Show>> byChannel=new HashMap<>();
        TimerIndex(List<Show> entries){
            for(Show t:entries){
                byId.put(t.id,t);
                byChannel.computeIfAbsent(t.channel,k->new ArrayList<>()).add(t);
            }
        }
        Show find(Show s){
            if(s==null)return null;
            Show exact=byId.get(s.dvr);
            if(exact!=null)return exact;
            List<Show> row=byChannel.get(s.channel);
            if(row!=null)for(Show t:row)if(t.same(s))return t;
            return null;
        }
    }
    private long fullGuideAt;
    private final Object guideLock=new Object();
    final boolean anon;
    String checks="";
    Server(JSONObject json){
        cfg=json;
        ep=new Endpoint(cfg.optString("url"),cfg.optString("port"));
        Endpoint.port(cfg.optString("htsp"));
        String user=cfg.optString("user"),pw=cfg.optString("pw");
        anon=user.isEmpty();
        OkHttpClient.Builder builder=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .connectTimeout(Math.max(2,cfg.optInt("timeout",8)),TimeUnit.SECONDS).callTimeout(Math.max(10,cfg.optInt("timeout",8)+4),TimeUnit.SECONDS);
        if(!anon){
            HttpUrl origin=HttpUrl.get(ep.base);
            builder.authenticator((route,response)->{
                HttpUrl req=response.request().url();
                if(!req.scheme().equals(origin.scheme())||!req.host().equals(origin.host())||req.port()!=origin.port()||
                   !req.encodedPath().startsWith(origin.encodedPath()))return null;
                if(response.priorResponse()!=null&&response.priorResponse().priorResponse()!=null)return null;
                for(String h:response.headers("WWW-Authenticate")){
                    if(h.regionMatches(true,0,"Digest",0,6)){
                        if(response.priorResponse()!=null&&!h.toLowerCase(Locale.ROOT).contains("stale=true"))return null;
                        DigestAuthenticator digest=new DigestAuthenticator(new com.burgstaller.okhttp.digest.Credentials(user,pw));
                        return digest.authenticate(route,response);
                    }
                }
                for(String h:response.headers("WWW-Authenticate"))
                    if(response.priorResponse()==null&&h.regionMatches(true,0,"Basic",0,5))return response.request().newBuilder()
                        .header("Authorization",okhttp3.Credentials.basic(user,pw)).build();
                return null;
            });
        }
        client=builder.build();
    }
    OkHttpClient isolated(boolean stream){
        OkHttpClient.Builder b=client.newBuilder().connectionPool(new ConnectionPool(0,1,TimeUnit.SECONDS));
        if(stream)b.callTimeout(0,TimeUnit.MILLISECONDS).readTimeout(20,TimeUnit.SECONDS);
        return b.build();
    }
    String getWith(OkHttpClient http,String path,NetJob job)throws Exception{
        Request.Builder request=new Request.Builder().url(ep.base+path);
        boolean ticket=!path.startsWith("api/");
        if(ticket)request.header("Cache-Control","no-cache, no-store").header("Pragma","no-cache");
        Call call=http.newCall(request.build());
        try(Response r=job==null?call.execute():job.execute(call)){
            if(!r.isSuccessful()||r.body()==null)throw new Problem("HTTP "+r.code()+(ticket?" · Ticket":" · API")+(r.code()==401||r.code()==403?Words.text(R.string.ui_check_credentials_and_permissions_353):Words.text(R.string.ui_check_server_path_354)),Startup.retryHttp(r.code()),r.code());
            if(ticket)return r.peekBody(131072).string();
            return jsonBody(r,16*1024*1024);
        }
    }
    // Bound the decoded response even for chunked or compressed replies.
    private String jsonBody(Response response,int maxBytes)throws IOException{
        ResponseBody body=response.body();
        if(body.contentLength()>maxBytes || body.source().request(maxBytes+1L))
            throw new Problem(Words.text(R.string.ui_tvheadend_response_too_large_narrow__355));
        return body.string();
    }
    JSONArray entries(String path)throws Exception{return entries(path,null);}
    JSONArray entries(String path,NetJob job)throws Exception{
        String raw=getWith(client,"api/"+path,job);
        if(job!=null)job.check();
        int start=0;
        while(start<raw.length()&&Character.isWhitespace(raw.charAt(start)))start++;
        if(raw.startsWith("[",start))return new JSONArray(raw);
        return new JSONObject(raw).getJSONArray("entries");
    }
    void discover(boolean testPorts)throws Exception{
        JSONArray list;
        try{list=entries("channel/grid?limit=50000");}catch(Exception e){
            list=entries("channel/list?numbers=0&sort=numname");
            try{
                JSONArray numbered=entries("channel/list?numbers=1&sort=numname");
                Map<String,String> labels=new HashMap<>();
                for(int j=0;j<numbered.length();j++){
                    JSONObject r=numbered.getJSONObject(j);labels.put(r.optString("key"),r.optString("val"));
                }
                for(int j=0;j<list.length();j++){
                    JSONObject r=list.getJSONObject(j);
                    r.put("number",Numbers.fromList(r.optString("val"),labels.get(r.optString("key"))));
                }
            }catch(Exception ignored){}
        }
        for(int i=0;i<list.length();i++){
            JSONObject row=list.getJSONObject(i);
            Station c=new Station(row);
            if(row.optBoolean("enabled",true)&&Endpoint.validId(c.id))stations.add(c);
        }
        stations.sort((a,b)->a.number.compareTo(b.number));
        if(stations.isEmpty())throw new Problem(Words.text(R.string.ui_no_authorised_channels_found_356),true);
        loadGroups();
        profiles.add("");
        try{
            JSONArray ps=entries("profile/list");
            for(int i=0;i<ps.length();i++){
                String name=ps.getJSONObject(i).optString("val","");
                if(!profiles.contains(name)&&!name.equalsIgnoreCase("htsp"))profiles.add(name);
            }
            checks=(profiles.size()-1)+Words.text(R.string.ui_profiles_357);
        }catch(Exception e){checks=Words.text(R.string.ui_profiles_unavailable_358);}
        if(!testPorts)return;
        try(Socket s=new Socket()){
            s.connect(new InetSocketAddress(ep.host,Endpoint.port(cfg.optString("htsp"))),2000);
            checks+=Words.text(R.string.ui_htsp_port_reachable_359);
        }catch(IOException e){checks+=Words.text(R.string.ui_htsp_port_unreachable_360);}
    }
    String stream(int index,String profile,boolean fresh,NetJob job)throws Exception{
        String path="playlist/ticket/channel/"+Endpoint.id(stations.get(index).id);
        String m3u=getWith(fresh?isolated(false):client,path,job);
        stations.get(index).playlistLogo=Picon.playlist(m3u);
        try{return ep.stream(m3u,profile,anon);}catch(Exception e){throw new Problem(Words.text(R.string.ui_no_playback_ticket_check_streaming_p_361),true);}
    }
    void loadGroups(){
        Nav.Group all=new Nav.Group("all",Words.text(R.string.all_channels));nav.groups.add(all);
        Map<String,Nav.Group> tags=new LinkedHashMap<>();
        try{
            JSONArray a;
            try{a=entries("channeltag/grid?limit=5000&sort=index");}catch(Exception e){a=entries("channeltag/list");}
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);
                String key=Show.field(o,"uuid","key"),name=Show.field(o,"name","val");
                if(o.optBoolean("enabled",true)&&!key.isEmpty()&&!name.isEmpty())
                    tags.put(key,new Nav.Group(key,name));
            }
        }catch(Exception ignored){}
        Set<String> bouquets=new HashSet<>();
        for(Station c:stations)if(!c.bouquet.isEmpty())bouquets.add(c.bouquet);
        if(!bouquets.isEmpty())try{
            JSONArray list=entries("bouquet/grid?limit=5000");
            for(int j=0;j<list.length();j++){
                JSONObject o=list.getJSONObject(j);String key=Show.field(o,"uuid"),name=Show.field(o,"name");
                if(bouquets.contains(key)&&!name.isEmpty()&&o.optBoolean("enabled",true))
                    tags.put("b:"+key,new Nav.Group("b:"+key,name));
            }
        }catch(Exception ignored){}
        for(int i=0;i<stations.size();i++){
            Station c=stations.get(i);index.put(c.id,i);all.addStation(i);
            Nav.Group bouquet=c.bouquet.isEmpty()?null:tags.get("b:"+c.bouquet);
            if(bouquet!=null)bouquet.addStation(i);
            for(String key:c.tags){
                Nav.Group tag=tags.get(key);
                if(tag!=null)tag.addStation(i);
            }
        }
        Map<String,Set<List<Integer>>> known=new HashMap<>();
        known.computeIfAbsent(all.title,k->new HashSet<>()).add(all.ids);
        for(Nav.Group g:tags.values()){
            if(!g.ids.isEmpty()&&known.computeIfAbsent(g.title,k->new HashSet<>()).add(g.ids))nav.groups.add(g);
        }
    }
    String post(String path,String key,String value)throws Exception{
        return post(path,key,value,"");
    }
    String post(String path,String key,String value,String config)throws Exception{
        return post(path,key,value,config,null);
    }
    private String post(String path,String key,String value,String config,NetJob job)throws Exception{
        FormBody.Builder form=new FormBody.Builder().add(key,value);
        if(!config.isEmpty())form.add("config_uuid",Endpoint.id(config));
        Request r=new Request.Builder().url(ep.base+"api/"+path)
            .post(form.build()).build();
        Call call=client.newBuilder().retryOnConnectionFailure(false).build().newCall(r);
        try(Response res=job==null?call.execute():job.execute(call)){
            if(!res.isSuccessful())throw new Problem("TVHeadend · HTTP "+res.code()+Words.text(R.string.ui_check_server_and_permissions_362));
            String body=res.body()==null?"":jsonBody(res,4*1024*1024);
            if(body.trim().startsWith("<"))throw new Problem(Words.text(R.string.ui_unexpected_server_response_363));
            return body;
        }
    }
    void refresh(NetJob job,Runnable available)throws Exception{
        synchronized(guideLock){job.check();refreshGuide(job,available);}
    }
    private void readShows(String path,int limit,NetJob job,java.util.function.Consumer<JSONObject> consume)throws Exception{
        Call call=client.newCall(new Request.Builder().url(ep.base+"api/"+path).build());
        try(Response r=job==null?call.execute():job.execute(call)){
            if(!r.isSuccessful()||r.body()==null)throw new Problem("TVHeadend · HTTP "+r.code()
                +Words.text(R.string.ui_check_server_and_permissions_362),Startup.retryHttp(r.code()),r.code());
            if(r.body().contentLength()>ShowFeed.MAX_BYTES)throw ShowFeed.tooLarge();
            ShowFeed.read(r.body().byteStream(),limit,job,consume);
        }
    }
    private void refreshGuide(NetJob job,Runnable available)throws Exception{
        long now=android.os.SystemClock.elapsedRealtime();
        Map<String,List<Show>> previous=guide;
        boolean reload=fullGuideAt==0||now-fullGuideAt>=180000;
        Map<String,List<Show>> map=new HashMap<>();
        List<Long> later=new ArrayList<>();
        long wallNow=Show.now();
        readShows("epg/events/grid?mode=now&limit=10000",10000,job,data->{
            Show s=new Show(data);
            if(!index.containsKey(s.channel))return;
            List<Show> old=previous.get(s.channel);
            Show next=old!=null&&old.size()>1?old.get(1):null;
            boolean usable=next!=null&&Playback.keepNext(s.next,next.event,s.stop,next.start,next.stop,wallNow);
            map.put(s.channel,usable?Arrays.asList(s,next):Collections.singletonList(s));
            if(s.next>0&&(!usable||reload))later.add(s.next);
        });
        job.check();
        if(previous.isEmpty()&&!later.isEmpty()){
            guide=new HashMap<>(map);
            available.run();
        }
        boolean complete=true;
        for(int j=0;j<later.size();j+=128){
            job.check();
            try{
                JSONArray block=new JSONArray(later.subList(j,Math.min(later.size(),j+128)));
                JSONArray results=new JSONObject(post("epg/events/load","eventId",block.toString(),"",job)).getJSONArray("entries");
                for(int n=0;n<results.length();n++){
                    Show s=new Show(results.getJSONObject(n));List<Show> row=map.get(s.channel);
                    if(row!=null&&row.get(0).next==s.event)map.put(s.channel,Arrays.asList(row.get(0),s));
                }
            }catch(Exception ignored){complete=false;break;}
        }
        job.check();
        if(reload&&complete)fullGuideAt=now;
        guide=map;
        available.run();
    }
    List<Show> schedule(String id,int days,NetJob job)throws Exception{
        long now=Show.now(),end=now+days*86400L;
        List<Show> list=new ArrayList<>();
        readShows("epg/events/grid?channel="+Endpoint.id(id)+"&limit=2500&sort=start",2500,job,row->{
            if(row.optLong("stop")<=now||row.optLong("start")>=end)return;
            Show s=new Show(row);
            if(id.equals(s.channel))list.add(s);
        });
        for(int i=1;i<list.size();i++)if(list.get(i).start<list.get(i-1).start){
            list.sort(Comparator.comparingLong(x->x.start));break;
        }
        return list;
    }
    volatile boolean configsLoaded;
    void configs(){
        Map<String,String> tmp=new LinkedHashMap<>();
        try{
            JSONArray a=entries("dvr/config/grid?limit=500");
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);
                String name=o.optString("name","");
                if(!name.isEmpty()&&o.optBoolean("enabled",true))tmp.put(Endpoint.id(o.getString("uuid")),name);
            }
        }catch(Exception ignored){return;}
        synchronized(dvrProfiles){dvrProfiles.clear();dvrProfiles.putAll(tmp);configsLoaded=true;}
    }
    List<Show> archive(boolean finished)throws Exception{return archive(finished,null);}
    synchronized List<Show> archive(boolean finished,NetJob job)throws Exception{
        if(job!=null)job.check();
        List<Show> items=new ArrayList<>();
        readShows("dvr/entry/grid_"+(finished?"finished":"upcoming")+"?limit=10000",10000,job,row->{
            Show s=new Show(row);
            if(Endpoint.validId(s.id)&&(!finished||!s.removed))items.add(s);
        });
        items.sort((x,y)->Playback.order(finished,x.real,y.real));
        if(job!=null)job.check();
        if(!finished)timers=new TimerIndex(items);
        return items;
    }
    Show timer(Show s){return timers.find(s);}
    String file(Show s,boolean fresh,NetJob job)throws Exception{
        String path="dvrfile/"+Endpoint.id(s.id);
        IOException last=null;
        for(String url:new String[]{"playlist/ticket/dvrid/"+s.id,"play/ticket/"+path}){
            try{return ep.recording(getWith(fresh?isolated(false):client,url,job),s.id,anon);}
            catch(Problem e){if(e.status==401||e.status==403)throw e;if(e.retryable)last=e;}
            catch(java.io.InterruptedIOException e){throw e;}
            catch(IOException e){last=e;}
            catch(Exception ignored){}
        }
        if(last!=null)throw last;
        throw new Problem(Words.text(R.string.ui_no_recording_ticket_check_dvr_and_st_364));
    }
    static final class Change {
        int pre,post,pri;
        String config;
        Change(int a,int b,int p,String c){pre=a;post=b;pri=p;config=c;}
        JSONObject params()throws Exception{
            JSONObject o=new JSONObject().put("start_extra",pre).put("stop_extra",post).put("pri",pri);
            if(!config.isEmpty())o.put("config_name",Endpoint.id(config));return o;
        }
    }
    synchronized String modify(Show target,Change change,boolean cancel)throws Exception{
        boolean create=target.id.isEmpty();
        archive(false);
        Show old=timer(target);
        if(create){
            if(old!=null||cancel||target.stop<=Show.now()||target.event<=0)throw new Problem(Words.text(R.string.ui_programme_expired_or_already_schedul_365));
            JSONArray a=entries("epg/events/load?eventId="+target.event);
            if(a.length()!=1)throw new Problem(Words.text(R.string.ui_programme_no_longer_available_366));
            Show fresh=new Show(a.getJSONObject(0));
            if(!fresh.same(target)||fresh.start!=target.start||fresh.stop!=target.stop||!fresh.title.equals(target.title)||!fresh.dvr.isEmpty())
                throw new Problem(Words.text(R.string.ui_programme_changed_or_already_schedul_367));
            JSONObject conf=change.params().put("channel",Endpoint.id(target.channel)).put("start",target.start).put("stop",target.stop)
                .put("title",new JSONObject().put("ger",target.title)).put("description",new JSONObject().put("ger",target.description))
                .put("enabled",true).put("broadcast",target.event);
            post("dvr/entry/create","conf",conf.toString());
        }else{
            if(old==null||!target.id.equals(old.id)||!target.channel.equals(old.channel)||old.start!=target.start||
               old.stop!=target.stop||!old.title.equals(target.title)||old.before!=target.before||old.after!=target.after||
               old.priority!=target.priority||!old.config.equals(target.config)||!Nav.canChange(old.status,old.real,Show.now()))
                throw new Problem(Words.text(R.string.ui_timer_changed_already_started_or_no__368));
            String uuid=Endpoint.id(old.id);
            if(cancel)post("dvr/entry/cancel","uuid",uuid);
            else{
                JSONObject update=change.params().put("uuid",uuid);
                if(change.config.equals(old.config))update.remove("config_name");
                post("idnode/save","node",update.toString());
            }
        }
        archive(false);
        Show after=timer(target);
        if(cancel){
            if(timers.byId.containsKey(target.id))throw new Problem(Words.text(R.string.ui_timer_still_present_please_check_369));
            return Words.text(R.string.ui_schedule_removed_370);
        }
        if(after==null)throw new Problem(Words.text(R.string.ui_timer_not_confirmed_check_recordings_371));
        if(after.before!=change.pre||after.after!=change.post||after.priority!=change.pri||
           (!change.config.isEmpty()&&!change.config.equals(after.config)))return Words.text(R.string.ui_timer_present_check_server_parameter_372);
        return create?Words.text(R.string.ui_recording_scheduled_373):Words.text(R.string.ui_changes_saved_374);
    }
}
