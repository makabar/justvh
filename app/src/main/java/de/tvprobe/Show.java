package de.tvprobe;
import org.json.*;
import java.util.*;

final class Show {
    final String subtitle,replayUrl,episodeUri;
    final String id,channel,name,title,description,icon,dvr,status,config;
    final long start,stop,event,next,real;
    final int before,after,priority;
    final boolean removed;
    private static final String[] LANGUAGES={"ger","deu","de","eng","und"};
    private static final String[] DESCRIPTION={"disp_description","description","disp_summary","summary","disp_extratext"};
    private static final String[] REPLAY={"restartUrl","catchupUrl","replayUrl","mediathekUrl","hbbtvUrl","videoUrl","url"};
    static String value(Object v){
        if(v==null||v==JSONObject.NULL)return "";
        if(v instanceof JSONObject){
            JSONObject o=(JSONObject)v;
            for(String k:LANGUAGES){
                String translated=o.optString(k);
                if(!translated.isEmpty())return translated;
            }
            Iterator<?> it=o.keys();return it.hasNext()?o.optString(it.next().toString()):"";
        }
        return v.toString();
    }
    static String field(JSONObject row,String key){
        return value(row.opt(key)).trim();
    }
    static String field(JSONObject row,String first,String second){
        String text=field(row,first);
        return text.isEmpty()?field(row,second):text;
    }
    static String field(JSONObject row,String... keys){
        for(String k:keys){String str=value(row.opt(k)).trim();if(!str.isEmpty())return str;}
        return "";
    }
    Show(JSONObject o){
        id=field(o,"uuid");channel=field(o,"channelUuid","channel");name=field(o,"channelName","channelname");
        title=field(o,"disp_title","title");icon=field(o,"channelIcon","channel_icon");
        String sub=field(o,"disp_subtitle","subtitle"),full=field(o,DESCRIPTION);
        subtitle=sub;episodeUri=field(o,"episodeUri","episodeURI");
        replayUrl=field(o,REPLAY);
        description=sub.isEmpty()||full.startsWith(sub)?full:sub+"\n\n"+full;
        start=o.optLong("start");stop=o.optLong("stop");
        event=o.optLong("eventId",o.optLong("broadcast"));
        next=o.optLong("nextEventId");dvr=field(o,"dvrUuid","uuid");status=field(o,"sched_status","dvrState");
        config=field(o,"config_name");before=o.optInt("start_extra");after=o.optInt("stop_extra");priority=o.optInt("pri",6);
        long when=o.optLong("start_real");real=when>0?when:start-60L*before;
        removed=o.optInt("fileremoved")!=0||o.optBoolean("fileremoved");
    }
    static long now(){return System.currentTimeMillis()/1000;}
    boolean on(){return start<=now()&&stop>now();}
    boolean recording(){return "recording".equals(status);}
    boolean scheduled(){return "scheduled".equals(status);}
    int duration(){return (int)Math.max(1,(stop-start+30)/60);}
    boolean same(Show x){return x!=null&&channel.equals(x.channel)&&((event>0&&event==x.event)||start==x.start);}
    static boolean sameBar(Show a,Show b){
        return a==b||a!=null&&a.sameBroadcast(b)&&a.stop==b.stop&&a.title.equals(b.title)
            &&a.subtitle.equals(b.subtitle)&&a.icon.equals(b.icon)&&a.dvr.equals(b.dvr)
            &&a.status.equals(b.status)&&a.episodeUri.equals(b.episodeUri)&&a.replayUrl.equals(b.replayUrl)
            &&a.description.equals(b.description)&&a.event==b.event;
    }
    boolean sameBroadcast(Show x){
        if(x==null||!channel.equals(x.channel)||start!=x.start)return false;
        return event>0&&x.event>0?event==x.event:title.equals(x.title);
    }
}
