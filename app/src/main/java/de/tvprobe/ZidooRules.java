package de.tvprobe;

import java.net.URI;
import java.util.Locale;

/** Device recognition is deliberately limited to the original Z9X. */
final class ZidooRules {
    // Portable settings use 0=media key, 1=red and 2=hold right.
    static int playKey(boolean z9x,int value){
        return z9x&&value==1?2:value;
    }
    static boolean isZ9x(String model,String product,String device){
        String id=(model+" "+product+" "+device).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+"," ");
        return !id.matches(".*Z9X *(PRO|8K).*")&&id.matches(".*\\b(ZIDOO *)?Z9X\\b.*");
    }
    static boolean candidate(String name,boolean encoder){
        String id=name.toLowerCase(Locale.ROOT);
        return !encoder&&id.matches("(omx|c2)\\.(realtek|rtk)\\..+")&&
            !id.contains("secure")&&!id.contains("software")&&!id.contains(".sw.");
    }
    static String mimeOf(String codec){
        if(codec==null)return "";
        switch(codec.trim().toLowerCase(Locale.ROOT)){
            case "avc1":case "avc3":case "h264":return "video/avc";
            case "hevc":case "h265":case "hev1":case "hvc1":return "video/hevc";
            case "mp2v":case "mpgv":return "video/mpeg2";
            case "mp4v":return "video/mp4v-es";
            case "vp09":case "vp90":return "video/x-vnd.on2.vp9";
            case "av01":return "video/av01";
            default:return "";
        }
    }
    static boolean preferNative(boolean manual,boolean available,java.util.Set<String> types,String codec){
        if(!available)return false;
        String mime=mimeOf(codec);
        return manual||types.isEmpty()||(!mime.isEmpty()&&!types.contains(mime));
    }
    static boolean valid(String url,String base,boolean anon,boolean recording){
        try{
            URI u=URI.create(url);
            if(!url.startsWith(base)||u.getHost()==null||u.getRawUserInfo()!=null||u.getRawFragment()!=null||
               !("http".equals(u.getScheme())||"https".equals(u.getScheme())))return false;
            String suffix=url.substring(base.length()).split("[?]",2)[0];
            if(!suffix.matches(recording?"dvrfile/[a-fA-F0-9]{32}":
                "stream/(channel/[a-fA-F0-9]{32}|channelid/[0-9]+|channelnumber/[0-9.]+)"))return false;
            boolean found=false;
            if(u.getRawQuery()!=null)for(String q:u.getRawQuery().split("&")){
                if(q.matches("ticket=[A-Za-z0-9._~-]+")&&!found)found=true;
                else if(!q.startsWith("profile=")||recording)return false;
            }
            return found||anon;
        }catch(RuntimeException invalid){return false;}
    }
    static boolean sameVideo(String requested,String playing){
        if(playing==null||playing.isEmpty())return false;
        // Some versions omit the query string in getPlayStatus.
        return requested.equals(playing)||requested.split("[?]",2)[0].equals(playing);
    }
    static long mark(long position,long duration,boolean finished){
        if(finished)return 0;
        if(position<0||duration<=0||position>duration)return -1;
        return GuideLogic.bookmark(position,duration,false,-1);
    }
    static String mime(String url,boolean live){
        String path=URI.create(url).getPath().toLowerCase(Locale.ROOT);
        if(path.endsWith(".mp4"))return "video/mp4";
        if(path.endsWith(".m3u8"))return "application/x-mpegURL";
        return live?"video/mp2t":"video/*";
    }
}
