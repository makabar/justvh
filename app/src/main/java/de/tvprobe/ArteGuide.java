package de.tvprobe;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * German ARTE player metadata. The page labels a currently airing episode
 * as live, although the episode itself may already have a separate VOD.
 * Never use a LIVE endpoint as an episode or trust a URL for a different ID.
 */
final class ArteGuide {
    static final String CONFIG="https://api.arte.tv/api/player/v2/config/de/";
    static final String SCHEDULE="https://api.arte.tv/api/player/v2/playlist/de/LIVE?platform=ARTE_NEXT";
    static final String NOW=CONFIG+"LIVE?platform=ARTE_NEXT";
    private static final Pattern ID=Pattern.compile("[0-9]{6}-[0-9]{3}-[A-Z]");
    private static final Pattern PAGE=Pattern.compile("/de/videos/([0-9]{6}-[0-9]{3}-[A-Z])(?:/.*)?");
    private static final Pattern MASTER=Pattern.compile("/.*/([0-9]{6}-[0-9]{3}-[A-Z])\\.m3u8");
    private static long time(String iso){
        // Handles both Z and signed offsets on older Android releases.
        return OffsetDateTime.parse(iso).toEpochSecond();
    }
    static String linkedId(String url){
        URI u=ReplayRules.trustedUri(url);
        if(u==null)return "";
        String host=u.getHost().toLowerCase(Locale.ROOT);
        String path=u.getPath();
        if("api.arte.tv".equals(host)&&path.startsWith("/api/player/v2/config/de/")){
            String id=path.substring(path.lastIndexOf('/')+1);
            return ID.matcher(id).matches()?id:"";
        }
        Matcher m;
        if("www.arte.tv".equals(host)||"arte.tv".equals(host))m=PAGE.matcher(path);
        else if("manifest-arte.akamaized.net".equals(host))m=MASTER.matcher(path);
        else return "";
        return m.matches()?m.group(1):"";
    }
    private static JSONObject attributes(String text)throws JSONException{
        return new JSONObject(text).getJSONObject("data").getJSONObject("attributes");
    }
    private static String replayId(JSONObject row){
        String id=row.optString("providerId","");
        if(!ID.matcher(id).matches()||!"de".equals(row.optString("language")))return "";
        JSONObject cfg=row.optJSONObject("config");
        if(cfg==null||!id.equals(linkedId(cfg.optString("replay",""))))return "";
        return id;
    }
    // Cache only what is needed to score a programme. Parse IDs and ISO
    // timestamps once per schedule, even if the viewer returns to ARTE.
    private final List<Entry> items=new ArrayList<>();
    static final class Entry {
        final String id,title,subtitle,description;
        final long seconds,start;
        private Entry(JSONObject row,String providerId,long at){
            id=providerId;start=at;
            title=row.optString("title","");subtitle=row.optString("subtitle","");
            description=row.optString("description","");
            JSONObject duration=row.optJSONObject("duration");
            seconds=duration==null?0:duration.optLong("seconds");
        }
        int rank(Catalogue epg){
            return epg.scheduleScore(title,subtitle,description,start,seconds);
        }
    }
    ArteGuide(String raw)throws JSONException{
        JSONArray rows=attributes(raw).getJSONArray("items");
        if(rows.length()>300||rows.length()==0)throw new JSONException("schedule");
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null)continue;
            String id=replayId(row);
            if(id.isEmpty())continue;
            try{items.add(new Entry(row,id,time(row.optString("beginRounded",""))));}
            catch(java.time.DateTimeException ignored){}
        }
        if(items.isEmpty())throw new JSONException("empty schedule");
    }
    Entry match(Catalogue epg){
        Catalogue.Best best=new Catalogue.Best();
        for(int i=0;i<items.size();i++){
            Entry item=items.get(i);
            best.offer(i,item.rank(epg),item.id);
        }
        return best.choice()<0?null:items.get(best.choice());
    }
    static Entry current(String raw,Catalogue epg,long now)throws JSONException{
        JSONObject a=attributes(raw);
        if(!a.optBoolean("live",false)||!a.isNull("error"))return null;
        JSONObject meta=a.getJSONObject("metadata"),rights=a.getJSONObject("rights");
        long start=time(rights.getString("begin")),end=time(rights.getString("end"));
        if(start>now||end<=now)return null;
        String id=replayId(meta);
        if(id.isEmpty())return null;
        Entry current=new Entry(meta,id,start);
        return current.rank(epg)>0?current:null;
    }
    enum Status { READY, NO_VIDEO, RESTRICTED, TIMING, WRONG_ID, LENGTH, INVALID }
    static final class Video {
        final Status status;
        final List<String> links;
        Video(Status status,List<String> links){this.status=status;this.links=links;}
        Video(Status status){this(status,Collections.emptyList());}
    }
    static Video video(String body,String id,long now,long slot){
        try{
            if(!ID.matcher(id).matches())return new Video(Status.WRONG_ID);
            JSONObject a=attributes(body);
            JSONObject restriction=a.optJSONObject("restriction");
            JSONObject region=restriction==null?null:restriction.optJSONObject("geoblocking");
            if(region!=null&&region.optBoolean("restrictedArea",false))return new Video(Status.RESTRICTED);
            if(!a.isNull("error"))return new Video(Status.NO_VIDEO);
            JSONObject meta=a.getJSONObject("metadata");
            if(!id.equals(meta.optString("providerId"))||!"de".equals(meta.optString("language"))||
                    a.optBoolean("live",true))return new Video(Status.WRONG_ID);
            JSONObject rights=a.optJSONObject("rights");
            if(rights!=null){
                if(!rights.isNull("begin")&&time(rights.getString("begin"))>now)return new Video(Status.TIMING);
                if(!rights.isNull("end")&&time(rights.getString("end"))<=now)return new Video(Status.TIMING);
            }
            JSONObject duration=meta.optJSONObject("duration");
            if(duration!=null&&duration.optLong("seconds")>0&&
                    !Catalogue.runtime(slot,duration.optLong("seconds"),true))return new Video(Status.LENGTH);
            JSONArray streams=a.optJSONArray("streams");
            if(streams==null)return new Video(Status.NO_VIDEO);
            Set<String> links=new LinkedHashSet<>();
            for(int i=0;i<streams.length();i++){
                JSONObject stream=streams.optJSONObject(i);
                if(stream==null||!stream.optString("protocol").contains("HLS"))continue;
                String url=stream.optString("url","");
                if(!ReplayRules.safe(url))continue;
                String linked=linkedId(url);
                if(!linked.isEmpty()&&!linked.equals(id))continue;
                JSONArray versions=stream.optJSONArray("versions");
                if(versions==null)continue;
                for(int k=0;k<versions.length();k++){
                    JSONObject audio=versions.optJSONObject(k);
                    if(audio!=null&&"de".equals(audio.optString("audioLanguage"))){links.add(url);break;}
                }
            }
            return links.isEmpty()?new Video(Status.NO_VIDEO):new Video(Status.READY,new ArrayList<>(links));
        }catch(JSONException|RuntimeException invalid){return new Video(Status.INVALID);}
    }
}
