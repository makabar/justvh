package de.tvprobe;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import org.videolan.libvlc.MediaPlayer;
import java.util.ArrayList;
import org.videolan.libvlc.interfaces.IMedia;
import java.util.HashMap;
import java.util.Objects;

/** Full metadata is read only when opening or confirming the selector.
 * No object references to a player are retained by a choice. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class AudioChoices {
    final TrackGroup group;
    final int id;
    final String name;
    final boolean selected,available;

    private AudioChoices(TrackGroup group,int id,String name,boolean selected,boolean available){
        this.group=group;this.id=id;this.name=name;this.selected=selected;this.available=available;
    }
    private static String translation(AudioLabels.Role role){
        switch(role){
            case DESCRIPTION:return Words.text(R.string.sound_description);
            case CLEAN:return Words.text(R.string.sound_clean);
            case HEARING:return Words.text(R.string.sound_hearing);
            case COMMENTARY:return Words.text(R.string.sound_commentary);
            case ORIGINAL:return Words.text(R.string.sound_original);
            case DUB:return Words.text(R.string.sound_dub);
            default:throw new AssertionError(role);
        }
    }
    private static String label(Format f){
        AudioLabels labels=new AudioLabels(f.language,f.sampleMimeType,Words.locale,AudioChoices::translation);
        if((f.roleFlags&C.ROLE_FLAG_DESCRIBES_VIDEO)!=0)labels.role(AudioLabels.Role.DESCRIPTION);
        if((f.roleFlags&C.ROLE_FLAG_ENHANCED_DIALOG_INTELLIGIBILITY)!=0)labels.role(AudioLabels.Role.CLEAN);
        if((f.roleFlags&C.ROLE_FLAG_COMMENTARY)!=0)labels.role(AudioLabels.Role.COMMENTARY);
        if((f.roleFlags&C.ROLE_FLAG_DUB)!=0)labels.role(AudioLabels.Role.DUB);
        labels.read(f.label);
        return AudioInfo.describe(f.language,f.sampleMimeType,f.channelCount,f.averageBitrate,labels.text(),Words.locale);
    }
    private static void fromVlc(MediaPlayer player,ArrayList<AudioChoices> out){
        MediaPlayer.TrackDescription[] descriptions=player.getAudioTracks();
        if(descriptions==null)return;
        int current=player.getAudioTrack();
        HashMap<Integer,IMedia.AudioTrack> meta=new HashMap<>();
        IMedia media=player.getMedia();
        if(media!=null){
            try{
                for(int i=0,n=media.getTrackCount();i<n;i++){
                    IMedia.Track track=media.getTrack(i);
                    if(track instanceof IMedia.AudioTrack)meta.put(track.id,(IMedia.AudioTrack)track);
                }
            }catch(RuntimeException ignored){
                // The input can be playable before VLC publishes stream metadata.
            }finally{media.release();}
        }
        AudioSet ids=new AudioSet();
        for(MediaPlayer.TrackDescription t:descriptions){
            if(t==null||!ids.addVlc(t.id))continue;
            IMedia.AudioTrack m=meta.get(t.id);
            String codec=m==null?null:m.codec;
            if(m!=null&&AudioInfo.codec(codec).isEmpty())codec=m.originalCodec;
            String language=m==null?null:m.language;
            AudioLabels labels=new AudioLabels(language,codec,Words.locale,AudioChoices::translation);
            labels.read(t.name);
            if(m!=null)labels.read(m.description);
            String name=AudioInfo.describe(language,codec,m==null?0:m.channels,
                m==null?0:m.bitrate,labels.text(),Words.locale);
            out.add(new AudioChoices(null,t.id,name,current==t.id,true));
        }
    }
    static AudioSet count(ExoPlayer exo,MediaPlayer vlc){
        if(exo!=null)return exoTracks(exo,null);
        AudioSet ids=new AudioSet();
        if(vlc!=null){
            MediaPlayer.TrackDescription[] tracks=vlc.getAudioTracks();
            if(tracks!=null)for(MediaPlayer.TrackDescription t:tracks)if(t!=null)ids.addVlc(t.id);
        }
        return ids;
    }
    static ArrayList<AudioChoices> list(ExoPlayer exo,MediaPlayer vlc){
        ArrayList<AudioChoices> out=new ArrayList<>();
        if(exo!=null)exoTracks(exo,out);
        else if(vlc!=null)fromVlc(vlc,out);
        return out;
    }
    private static AudioSet exoTracks(ExoPlayer exo,ArrayList<AudioChoices> out){
        AudioSet ids=new AudioSet();
        boolean progressive=exo.getCurrentManifest()==null;
        for(Tracks.Group g:exo.getCurrentTracks().getGroups()){
            if(g.getType()!=C.TRACK_TYPE_AUDIO)continue;
            for(int i=0;i<g.length;i++){
                Format f=g.getTrackFormat(i);
                boolean selected=g.isTrackSelected(i),supported=g.isTrackSupported(i);
                if(!ids.registerTrack(AudioInfo.exoPid(f.id,progressive,f.containerMimeType),supported,selected))continue;
                if(out!=null)out.add(new AudioChoices(g.getMediaTrackGroup(),i,label(f),selected,selected||supported));
            }
        }
        return ids;
    }
    boolean apply(ExoPlayer exo,MediaPlayer vlc,int delayMs){
        // A PMT update may have replaced the selectable streams while the panel was open.
        for(AudioChoices now:list(exo,vlc)){
            if(!Objects.equals(group,now.group)||now.id!=id||!name.equals(now.name))continue;
            if(!now.available)return false;
            if(now.selected)return true;
            if(group!=null&&exo!=null){
                exo.setTrackSelectionParameters(exo.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,false)
                    .setOverrideForType(new TrackSelectionOverride(group,id)).build());
                return true;
            }
            if(vlc==null||!vlc.setAudioTrack(id))return false;
            vlc.setAudioDelay(delayMs*1000L);
            return true;
        }
        return false;
    }
}
