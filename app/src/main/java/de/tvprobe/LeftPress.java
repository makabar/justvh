package de.tvprobe;

/** One gesture, one action. A cancelled press never becomes a short click. */
final class LeftPress {
    static final int HOLD_MS=600;
    static final int NONE=0,MENU=1,AUDIO=2;
    private long started;
    private int stream;
    private boolean pressed,handled;
    boolean pending(){return pressed;}
    void down(long time,int epoch){started=time;stream=epoch;pressed=true;handled=false;}
    void cancel(){pressed=false;handled=false;}
    int handle(long time,int epoch,boolean up,boolean allowed){
        if(!pressed)return NONE;
        if(!allowed||stream!=epoch)handled=true;
        if(up)pressed=false;
        if(handled)return NONE;
        if(time-started>=HOLD_MS){handled=true;return AUDIO;}
        return up?MENU:NONE;
    }
}
