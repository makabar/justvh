package de.tvprobe;

import java.util.HashSet;

/** Identity comes from an elementary stream, never from a language or codec.
 * VLC includes a synthetic "disable" entry. Media3 also lists unsupported tracks. */
final class AudioSet {
    private final HashSet<Integer> ids=new HashSet<>();
    private int count;
    boolean addVlc(int id){
        if(id<0||!ids.add(id))return false;
        count++;return true;
    }
    boolean addExo(boolean supported,int pid){
        // Without a verified PID the group/index pair is the selectable identity.
        // Each pair occurs once when iterating the player's current tracks.
        if(!supported||(pid>=0&&!ids.add(pid)))return false;
        count++;return true;
    }
    private int playable;
    boolean registerTrack(int pid,boolean supported,boolean selected){
        if(!addExo(true,pid))return false;
        if(supported||selected)playable++;
        return true;
    }
    int total(){return count;}
    int playable(){return playable;}
    boolean multiple(){return count>1;}
}
