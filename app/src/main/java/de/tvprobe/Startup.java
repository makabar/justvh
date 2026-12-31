package de.tvprobe;

import java.util.Map;

/** The live channel is identified by its TVHeadend UUID, never by list position. */
final class Startup {
    // Same hardware match as the private Mi TV installer. A saved portable
    // player setting must survive this build-specific compatibility test.
    static boolean miTv(String model,String device){
        return (model!=null&&model.contains("MSSP3"))||"machuca".equalsIgnoreCase(device);
    }
    static boolean protectVideo(boolean miTv,boolean zidoo,boolean explicitChoice){
        return miTv&&!zidoo&&!explicitChoice;
    }
    static boolean confirmVideo(boolean active,boolean live,boolean pending,long stable,int current,int expected){
        return active&&live&&!pending&&stable>0&&current==expected;
    }
    static boolean requestBoot(boolean alreadyStarted,long lastRequest,long now,boolean normalBoot){
        return !alreadyStarted&&(lastRequest<0||(normalBoot&&now-lastRequest>=1500));
    }
    static int select(Nav nav,Map<String,Integer> index,String station,boolean hideAll,String group){
        Integer id=index.get(station);
        nav.configure(hideAll,id==null?-1:id,group);
        return id!=null?id:nav.groups.get(nav.active).ids.get(0);
    }
    static boolean externalReturn(boolean handoff,int previousBoot,int currentBoot,boolean bootIntent){
        return handoff&&!bootIntent&&previousBoot>=0&&previousBoot==currentBoot;
    }
    static boolean retryHttp(int status){
        return Playback.transientHttp(status);
    }
    static int retrySeconds(int failures){
        return 1<<Math.min(4,Math.max(0,failures));
    }
    static boolean resumeAfterStop(boolean connecting,boolean powerOff,boolean configured,
                                   boolean handingOff,boolean saving){
        return connecting||(powerOff&&configured&&!handingOff&&!saving);
    }
}
