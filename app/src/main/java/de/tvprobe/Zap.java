package de.tvprobe;

/** Live switch policy. Times use the same monotonic clock, in milliseconds.
 * Ticket and teardown overlap, so their times must never be added together. */
final class Zap {
    static final int START_MS=350, REBUFFER_MS=1200;
    static boolean reveal(boolean live,boolean frame,boolean playing){
        return frame&&(!live||playing);
    }
    static final int BUFFER_MS=600;
    static final int RELEASE_GUARD_MS=440;
    static final int BURST_WINDOW_MS=230, SETTLE_MS=150;
    static final int LIVE_TARGET_BYTES=16*1024*1024;
    private static boolean burst(long previous,long now,int window){
        return previous>=0&&now>=previous&&now-previous<window;
    }
    // A Mi TV decoder can still be starting when another press arrives.
    // Wait for a quiet interval. Fetch the ticket in parallel when practical.
    static int gate(boolean miTv,boolean held,long previous,long now,boolean pending){
        if(!miTv)return 0;
        if(held)return RELEASE_GUARD_MS;
        return pending||burst(previous,now,850)?440:280;
    }
    static int vlcGate(boolean held,long previous,long now,boolean pending){
        if(held)return RELEASE_GUARD_MS;
        return pending||burst(previous,now,850)?560:360;
    }
    static int ticketDelay(boolean miTv,boolean held,long previous,long now){
        if(!miTv||held)return delay(held,previous,now);
        return burst(previous,now,850)?180:0;
    }
    static long remaining(long earliest,long now){
        return Math.max(0,earliest-now);
    }
    static boolean current(int stamp,int epoch,boolean active,boolean finishing,boolean pending){
        return stamp==epoch&&active&&!finishing&&pending;
    }
    static final int BACKGROUND_MS=400;
    final long input,begin;
    long teardown,queued,playerStart=-1;
    volatile long ticketStart=-1,ticketEnd=-1;
    boolean reused, fallback;
    Zap(long event,long now){
        begin=now;
        input=event>0&&event<=now?event:now;
    }
    static int delay(boolean held,long previous,long now){
        if(held)return RELEASE_GUARD_MS;
        return burst(previous,now,BURST_WINDOW_MS)?SETTLE_MS:0;
    }
    static boolean reusable(boolean enabled,boolean live,boolean ready,boolean changed,
                            boolean compatible,boolean direct){
        return enabled&&live&&ready&&changed&&compatible&&!direct;
    }
    static long ms(long from,long to){return from<0||to<from?-1:to-from;}
    long total(long now){return ms(input,now);}
    String timing(long now){
        return "timing_"+ms(queued,ticketStart)+"_"+ms(ticketStart,ticketEnd)
            +"_"+ms(ticketEnd,playerStart)+"_"+ms(playerStart,now);
    }
}
