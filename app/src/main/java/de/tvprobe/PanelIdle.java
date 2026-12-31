package de.tvprobe;

/** Monotonic deadline for the active overlay. A data refresh is not interaction. */
final class PanelIdle {
    static final int DEFAULT=60, STEP=5, MAX=300;
    static final String MENU="menuSec", EPG="epgSec";
    private long last;
    private int seconds;

    static String key(String page){
        switch(page){
            case "menu":case "programMenu":case "settings":case "sub":case "sleep":case "audio":
                return MENU;
            case "grid":case "gridDrop":case "schedule":case "event":
                return EPG;
            default:return null;
        }
    }
    static int valid(int value){
        return value>=0&&value<=MAX&&value%STEP==0?value:DEFAULT;
    }
    static int next(int current,int delta){
        return Math.floorMod(valid(current)/STEP+delta,MAX/STEP+1)*STEP;
    }
    void open(int value,long origin){
        seconds=valid(value);
        last=origin;
    }
    void clear(){seconds=0;}
    void interact(long now){last=now;}
    boolean enabled(){return seconds!=0;}
    long anchor(long now){return enabled()?last:now;}
    long deadline(){return last+seconds*1000L;}
    boolean expired(long now){return enabled()&&now>=deadline();}
}
