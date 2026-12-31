package de.tvprobe;

import java.util.*;
import org.json.JSONException;

/**
 * One lookup for a specific TVH event. One worker owns the small schedule cache.
 * Positive media links, failures and TVH data never enter that cache.
 * The UI separately checks the channel, policy and event again on delivery.
 */
final class ReplaySearch {
    static final int OFF=0,TVH=1,COMBINED=2,VIDEOS=3;
    private ArteGuide schedule;
    private long expires;
    static final class Result {
        final Replay hit;
        final boolean temporary,denied;
        final String report;
        Result(Replay hit,boolean temporary,boolean denied,String report){
            this.hit=hit;this.temporary=temporary;this.denied=denied;this.report=report;
        }
    }
    Result find(NetJob job,Show event,Server.Station station,int mode){
        return find(new ReplayNetwork(job),event,station.route().domestic,mode,Show.now());
    }
    Result find(ReplayNetwork net,Show event,Broadcasters station,int mode,long now){
        Attempt task=new Attempt(net,event,station,mode,now);
        try{return task.finish(task.resolve());}
        catch(RuntimeException unexpected){
            return new Result(null,true,false,"internal");
        }
    }
    private final class Attempt {
        final Show event;
        final Broadcasters station;
        final boolean arte;
        final int mode;
        final long now;
        final ReplayNetwork net;
        final ReplayProbe probe;
        Catalogue match;
        final Set<String> tried=new HashSet<>();
        final long started=System.nanoTime();
        MediathekIndex index;
        String primary="skip",catalogue="skip",source="none",timedId="";
        boolean denied=false;
        Replay window;
        long expectedLength;
        Attempt(ReplayNetwork net,Show event,Broadcasters station,int mode,long now){
            this.event=event;this.station=station;this.mode=mode;this.now=now;
            this.net=net;
            probe=new ReplayProbe(net,event);
            expectedLength=event.stop-event.start;
            arte=station!=null&&"ARTE".equals(station.station);
        }
        Result finish(Replay hit){
            long ms=(System.nanoTime()-started)/1000000;
            int queries=index==null?0:index.queries;
            int rows=index==null?0:index.rows;
            // Only finite status codes and counts may leave this search. Never add
            // titles, credentials, URLs, programme identifiers or exception messages.
            String report=(station==null?"other":arte?"arte":"index")+"_"+mode+"_"+primary+"_"+catalogue+
                "_"+queries+"_"+rows+"_"+probe.reason+"_"+(net.lastError.isEmpty()?"ok":net.lastError)+
                "_"+source+"_"+(hit==null?"missing":hit.window?"window":"vod")+"_"+net.requests+"_"+ms;
            return new Result(hit,net.transientFailure||index!=null&&index.unavailable,denied,report);
        }
        Replay resolve(){
            if(mode<TVH||mode>VIDEOS||event.start>now||event.stop<=now)return null;
            // User-supplied media remain first. A time-shift window must not
            // displace a complete replay unless the user requested TVH only.
            for(String url:new String[]{event.replayUrl,event.episodeUri}){
                Replay candidate=probe.verify(url,mode!=VIDEOS,0);
                if(candidate==null)continue;
                if(!candidate.window){source="tvh";return candidate;}
                if(window==null)window=candidate;
            }
            if(mode==TVH||station==null||!net.room())return fallback();
            match=new Catalogue(event.title,event.subtitle,event.description,event.start,expectedLength);
            if(arte&&net.room()){
                Replay found=fromSchedule();
                if(found!=null){source="provider";return found;}
            }
            if(!denied&&!match.title.isEmpty()&&net.room()){
                Replay found=fromIndex();
                if(found!=null){source="index";return found;}
            }
            return fallback();
        }
        private Replay fallback(){
            if(mode!=TVH&&mode!=COMBINED)return null;
            if(window!=null){source="tvh";return window;}
            if(mode==COMBINED&&station!=null&&!station.live.isEmpty()&&net.room()){
                Replay live=probe.verify(station.live,true,0);
                if(live!=null&&live.window){source="live";return live;}
            }
            return null;
        }
        private Replay fromSchedule(){
            primary="schedule";
            ArteGuide.Entry selected=null;
            try{
                if(schedule==null||now>=expires){
                    String raw=net.json(ArteGuide.SCHEDULE);
                    schedule=raw.isEmpty()?null:new ArteGuide(raw);
                    expires=now+300;
                }
                if(schedule!=null)selected=schedule.match(match);
            }catch(JSONException|RuntimeException invalid){schedule=null;primary="invalid";}
            if(selected==null&&net.room()){
                // The live metadata is an independent source during a day change
                // or when the playlist has not caught up with a schedule change.
                primary="now";
                try{
                    String raw=net.json(ArteGuide.NOW);
                    if(!raw.isEmpty())selected=ArteGuide.current(raw,match,now);
                }catch(JSONException|RuntimeException invalid){primary="invalid";}
            }
            if(selected==null){
                if(!primary.equals("invalid"))primary=schedule==null?"unavailable":"nomatch";
                return null;
            }
            timedId=selected.id;
            expectedLength=selected.seconds;
            boolean second=primary.equals("now");
            Replay r=episode(timedId);
            if(r!=null)primary=second?"now":"schedule";
            return r;
        }
        private Replay episode(String id){
            if(!net.room()||id.isEmpty()||!tried.add(id))return null;
            String json=net.json(ArteGuide.CONFIG+id);
            if(json.isEmpty()){primary="config";return null;}
            ArteGuide.Video checked=ArteGuide.video(json,id,now,expectedLength);
            switch(checked.status){
                case RESTRICTED:case TIMING:
                    denied=true;primary=checked.status==ArteGuide.Status.TIMING?"timing":"region";return null;
                case WRONG_ID:primary="identity";return null;
                case NO_VIDEO:primary="novideo";return null;
                case LENGTH:primary="duration";return null;
                case INVALID:primary="invalid";return null;
                default:break;
            }
            primary="manifest";
            for(String link:checked.links){
                Replay hit=probe.verify(link,false,expectedLength);
                if(hit!=null)return hit;
                if(!net.room())break;
            }
            return null;
        }
        private Replay fromIndex(){
            index=new MediathekIndex(match,station);
            List<String> terms=Catalogue.queries(event.title,event.subtitle,true);
            catalogue="empty";
            MediathekIndex.Edition best=null;
            query:for(String term:terms){
                for(String label:station.catalogues){
                    if(index.queries>=Catalogue.QUERY_LIMIT||!net.reserve(2,1800))break query;
                    index.request(net,label,term);
                    best=index.winner();
                    if(best!=null&&best.rank>=100)break query;
                    if(index.unavailable&&(net.lastError.equals("http429")||net.lastError.equals("dns")
                            ||net.lastError.equals("tls")||net.lastError.equals("timeout")))break query;
                }
            }
            if(best==null){
                catalogue=index.ambiguous?"ambiguous":index.unavailable?"unavailable":index.rows>0?"nomatch":"empty";
                return null;
            }
            catalogue="media";
            if(arte){
                // Old index rows sometimes hold expired delivery URLs. Prefer
                // a fresh player config, and do not silently substitute a
                // different episode if the broadcaster supplied a timed ID.
                if(!timedId.isEmpty()&&!best.arteIds.isEmpty()&&!best.arteIds.contains(timedId)){
                    catalogue="conflict";return null;
                }
                for(String id:best.arteIds){
                    if(!timedId.isEmpty()&&!timedId.equals(id))continue;
                    Replay hit=episode(id);
                    if(denied)return null;
                    if(hit!=null){catalogue="found";return hit;}
                }
            }
            for(String link:best.links()){
                if(!net.room())break;
                Replay hit=probe.verify(link,false,arte?expectedLength:0);
                if(hit!=null){catalogue="found";return hit;}
            }
            return null;
        }
    }
}
