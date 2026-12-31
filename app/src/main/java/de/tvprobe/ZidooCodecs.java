package de.tvprobe;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import java.util.*;

/** Registry evidence, never a claim about which component LibVLC actually opened. */
final class ZidooCodecs {
    final Set<String> types=new TreeSet<>();
    final Set<String> names=new TreeSet<>();
    static ZidooCodecs scan(){
        ZidooCodecs list=new ZidooCodecs();
        try{
            for(MediaCodecInfo c:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){
                try{
                    if(!ZidooRules.candidate(c.getName(),c.isEncoder()))continue;
                    for(String type:c.getSupportedTypes()){
                        String mime=type.toLowerCase(Locale.ROOT);
                        if(!mime.startsWith("video/"))continue;
                        list.types.add(mime);
                        list.names.add(c.getName());
                    }
                }catch(RuntimeException ignored){}
            }
        }catch(RuntimeException|LinkageError unavailable){
            android.util.Log.w("JusTVH","Z9X codec registry unavailable");
        }
        android.util.Log.i("JusTVH","Z9X advertised "+list.types);
        return list;
    }
    String summary(){
        return "Realtek · MediaCodec\n"+(types.isEmpty()?"—":String.join("   ",types)+"\n"+String.join("   ",names));
    }
}
