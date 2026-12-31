package de.tvprobe;

import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.interfaces.IMedia;
import java.lang.reflect.Method;

/** Older LibVLC versions cache the Java track list. Query a new native snapshot of
 * the existing stream only. If that entry point is absent, skip profile trims. */
final class LiveAudio {
    private static Method lookup(){
        try{
            Method method=Media.class.getDeclaredMethod("nativeGetTracks");
            method.setAccessible(true);
            return method;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
    }
    private static final Method SNAPSHOT=lookup();
    static String input(MediaPlayer player){
        if(SNAPSHOT==null)return AudioSync.UNKNOWN;
        IMedia media=null;
        try{
            int id=player.getAudioTrack();
            if(id<0)return AudioSync.UNKNOWN;
            media=player.getMedia();
            if(!(media instanceof Media)||media.isReleased())return AudioSync.UNKNOWN;
            IMedia.Track[] tracks=(IMedia.Track[])SNAPSHOT.invoke(media);
            if(tracks!=null)for(IMedia.Track track:tracks){
                if(track instanceof IMedia.AudioTrack&&track.id==id){
                    IMedia.AudioTrack audio=(IMedia.AudioTrack)track;
                    return AudioSync.source(audio.codec,audio.originalCodec,audio.channels);
                }
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){
            return AudioSync.UNKNOWN;
        }finally{if(media!=null)media.release();}
        return AudioSync.UNKNOWN;
    }
}
