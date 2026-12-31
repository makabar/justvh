package de.tvprobe;

import java.net.URI;
import java.util.*;
import java.util.regex.*;
import okhttp3.HttpUrl;

/** A positive lookup always requires a media probe, even for an exact episode ID. */
final class ReplayProbe {
    private static final Pattern CODECS=Pattern.compile("CODECS=\"([^\"]+)\"");
    private static final Pattern AUDIO=Pattern.compile("(?:^|,)LANGUAGE=\"(?:de|deu|ger)(?:-[A-Za-z0-9]{1,8})*\"(?:,|$)",Pattern.CASE_INSENSITIVE);
    private final ReplayNetwork net;
    private final Show show;
    private final Set<String> attempted=new HashSet<>();
    String reason="none";
    ReplayProbe(ReplayNetwork net,Show show){this.net=net;this.show=show;}
    private static String mediaPath(String url){
        URI uri=ReplayRules.trustedUri(url);
        if(uri==null)return "";
        String path=uri.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith(".mp4")||path.endsWith(".m3u8")?path:"";
    }
    static boolean media(String url){return !mediaPath(url).isEmpty();}
    Replay verify(String url,boolean allowWindow,long arteDuration){
        if(!net.room()||attempted.contains(url))return null;
        String path=mediaPath(url);
        if(path.isEmpty())return null;
        attempted.add(url);
        if(path.endsWith(".mp4")){
            String mp4=net.mp4(url);
            reason=mp4.isEmpty()?"mp4bad":"mp4";
            return mp4.isEmpty()?null:new Replay(show,mp4,false);
        }
        ReplayNetwork.Body master=net.playlist(url);
        if(master==null||!master.text.startsWith("#EXTM3U")){reason="manifest";return null;}
        int kind;
        if(master.text.contains("#EXT-X-STREAM-INF:")){
            List<String> primary=new ArrayList<>(),extra=new ArrayList<>();
            boolean audio=false,de=false;
            String variant=null;
            for(String raw:master.text.split("\\r?\\n")){
                String line=raw.trim();
                if(line.startsWith("#EXT-X-MEDIA:")&&line.contains("TYPE=AUDIO")){
                    audio=true;
                    if(AUDIO.matcher(line).find())de=true;
                }
                if(line.startsWith("#EXT-X-STREAM-INF:")){variant=line;continue;}
                if(variant==null||line.isEmpty()||line.startsWith("#"))continue;
                HttpUrl child=master.url.resolve(line);
                Matcher codecs=CODECS.matcher(variant);
                boolean compatible=!codecs.find()||codecs.group(1).contains("avc");
                variant=null;
                if(child==null||!ReplayRules.safe(child.toString()))continue;
                (compatible?primary:extra).add(child.toString());
            }
            if(arteDuration>0&&audio&&!de){reason="language";return null;}
            primary.addAll(extra);
            kind=-1;
            int attempts=0;
            for(String child:new LinkedHashSet<>(primary)){
                if(attempts>=6||!net.room()||(attempts>=3&&!net.reserve(2,1200)))break;
                attempts++;
                ReplayNetwork.Body variantBody=net.playlist(child);
                if(variantBody==null)continue;
                kind=kind(variantBody.text,arteDuration);
                if(kind==1&&!allowWindow)continue;
                if(kind>=0)break;
            }
        }else kind=kind(master.text,arteDuration);
        if(kind<0){reason="playlist";return null;}
        if(kind==1&&!allowWindow){reason="live";return null;}
        // Preserve the master so Media3 can select audio, captions and bitrate.
        reason=kind==1?"window":"hls";
        return new Replay(show,url,kind==1);
    }
    private int kind(String body,long arteDuration){
        ReplayRules.Playlist parsed=ReplayRules.inspect(body,show.start*1000);
        if(arteDuration>0&&parsed.kind==0&&!Catalogue.runtime(arteDuration,parsed.seconds,true))return -1;
        return parsed.kind;
    }
}
