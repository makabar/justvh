package de.tvprobe;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.regex.Pattern;
import java.text.Normalizer;
final class ReplayRules {
    // Keep confirmed offers across a failed periodic refresh. The next
    // programme, station or source selection must start from a clean slate.
    static boolean keepOffer(boolean same,boolean valid,boolean oldWindow,
                             boolean noResult,boolean newWindow,int misses){
        // A live playlist can roll past the start. Only retain a verified
        // standalone video and only until the next two retries have failed.
        return same&&valid&&!oldWindow&&misses<2&&(noResult||newWindow);
    }
    static long retryMs(int failures){
        return failures==1?20000L:failures==2?45000L:90000L;
    }
    // Media3 times for live HLS are relative to the sliding playlist, never to the show.
    static long available(long span,long offset,long windowMs){
        if(windowMs<=0||span<=0)return 0;
        return Math.max(0,Math.min(span,windowMs-offset));
    }
    static long seekable(long position,long offset,long available){
        long first=Math.max(0,-offset);
        return Math.max(first,Math.min(position,available-1000));
    }
    static boolean canResume(long position,long offset,long span,long windowMs){
        return position>=0&&position<span&&offset+position>=0&&offset+position<windowMs;
    }
    private static final Pattern MARKS=Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS=Pattern.compile("[^a-z0-9]+");
    private static final Pattern OFFSET=Pattern.compile("([+-][0-9]{2})([0-9]{2})$");
    static String norm(String text){
        String lower=text.toLowerCase(Locale.ROOT);
        // Skip regular expressions for plain channel labels and normalized comparisons.
        boolean simple=true;
        for(int i=0;i<lower.length();i++){
            char ch=lower.charAt(i);
            if(ch>127){
                lower=MARKS.matcher(Normalizer.normalize(lower,Normalizer.Form.NFD)).replaceAll("").replace("ß","ss");
                simple=false;break;
            }
            if(ch>='a'&&ch<='z'||ch>='0'&&ch<='9')continue;
            if(ch!=' '||i==0||i==lower.length()-1||lower.charAt(i-1)==' ')simple=false;
        }
        return simple?lower:SEPARATORS.matcher(lower).replaceAll(" ").trim();
    }
    private static final String[] HOSTS={
                "ard.de","ardmediathek.de","ard-mcdn.de","daserste.de","zdf.de","zdfheute.de",
                "zdf-cdn.live","zdfvod.de","zdfmediathek.de","zdf-cdn.de","akamaized.net","akamaihd.net","wdr.de",
                "ndr.de","br.de","rbb-online.de","swr.de","mdr.de","hr.de","sr.de","radiobremen.de","dw.com",
                "arte.tv","3sat.de","kika.de","phoenix.de","tagesschau.de","sr-mediathek.de","swrmediathek.de",
                "rbb24.de","butenunbinnen.de","brmediathek.de"
    };
    static URI trustedUri(String url){
        if(url==null||url.isEmpty())return null;
        try{
            URI u=URI.create(url);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getRawUserInfo()!=null||
               (u.getPort()!=-1&&u.getPort()!=443))return null;
            String h=u.getHost().toLowerCase(Locale.ROOT);
            for(String suffix:HOSTS){
                int prefix=h.length()-suffix.length();
                if((prefix==0||prefix>0&&h.charAt(prefix-1)=='.')&&h.endsWith(suffix))return u;
            }
        }catch(IllegalArgumentException ignored){}
        return null;
    }
    static boolean safe(String url){return trustedUri(url)!=null;}

    // Probe and validate the run time in one pass. A full-size film can
    // have thousands of segment paths that need never become Java strings.
    static final class Playlist {
        final int kind;
        final long seconds;
        Playlist(int kind,long seconds){this.kind=kind;this.seconds=seconds;}
    }
    private static final Playlist INVALID=new Playlist(-1,0), WINDOW=new Playlist(1,0);
    static Playlist inspect(String list,long start){
        if(list==null)return INVALID;
        try{
            int pos=0,limit=list.length();
            while(pos<limit&&list.charAt(pos)<=' ')pos++;
            if(pos<limit&&list.charAt(pos)=='\ufeff')pos++;
            while(pos<limit&&list.charAt(pos)<=' ')pos++;
            if(!list.startsWith("#EXTM3U",pos))return INVALID;
            long ms=0;
            double seconds=0;
            boolean found=false,waiting=false,vod=false;
            String timestamp=null;
            long beforeTimestamp=0;
            while(pos<limit){
                int end=list.indexOf('\n',pos);
                if(end<0)end=limit;
                int from=pos;pos=end+1;
                while(from<end&&list.charAt(from)<=' ')from++;
                while(end>from&&list.charAt(end-1)<=' ')end--;
                if(end==from)continue;
                if(list.charAt(from)!='#'){
                    if(waiting){found=true;waiting=false;}
                    continue;
                }
                if(list.startsWith("#EXTINF:",from)){
                    if(waiting)return INVALID;
                    int until=from+8;
                    while(until<end&&list.charAt(until)!=',')until++;
                    double part=Double.parseDouble(list.substring(from+8,until));
                    if(!Double.isFinite(part)||part<=0||part>86400)return INVALID;
                    seconds+=part;
                    ms+=Math.round(part*1000);
                    waiting=true;
                }else if(end-from=="#EXT-X-ENDLIST".length()&&list.startsWith("#EXT-X-ENDLIST",from)){
                    vod=true;
                }else if(timestamp==null&&list.startsWith("#EXT-X-PROGRAM-DATE-TIME:",from)){
                    timestamp=list.substring(from+"#EXT-X-PROGRAM-DATE-TIME:".length(),end).trim();
                    beforeTimestamp=ms;
                }
            }
            if(!found||waiting)return INVALID;
            if(vod)return new Playlist(0,Math.round(seconds));
            if(timestamp==null)return INVALID;
            long first=OffsetDateTime.parse(OFFSET.matcher(timestamp).replaceFirst("$1:$2"))
                    .toInstant().toEpochMilli()-beforeTimestamp;
            return covers(start,first,ms)?WINDOW:INVALID;
        }catch(NumberFormatException|java.time.DateTimeException|ArithmeticException bad){return INVALID;}
    }
    static boolean covers(long start,long first,long length){
        return first>0&&length>0&&start>=first+3000&&start<first+length-1000;
    }
}
