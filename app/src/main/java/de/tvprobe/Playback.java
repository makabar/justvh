package de.tvprobe;

final class Playback {
    static final int BAR=179,DETAIL=287;
    static int archiveTab(int tab,int delta){return Math.floorMod(tab+delta,3);}
    static boolean includeRecording(int tab,boolean active){return tab==0||(tab==2)==active;}
    static int height(boolean more,boolean stats){return BAR+(more?DETAIL:0)+(stats?21:0);}
    static int order(boolean finished,long a,long b){return finished?Long.compare(b,a):Long.compare(a,b);}
    static long jump(long at,long duration,int direction,int repeats){
        long step=repeats<3?10_000:repeats<10?30_000:60_000;
        long to=at+direction*step;
        return Math.max(0,duration<=0?to:Math.min(to,duration-1000));
    }
    static boolean keepNext(long expected,long actual,long currentStop,long nextStart,long nextStop,long now){
        return expected>0 && expected==actual && currentStop==nextStart && nextStop>now;
    }
    enum Fault { NETWORK,TICKET_AUTH,PLAYER,NO_PICTURE,FINAL }
    static boolean transientHttp(int code){
        return code==408||code==429||(code>=500&&code<600);
    }
    static Fault http(int code,boolean ticket){
        if(code==401)return ticket?Fault.TICKET_AUTH:Fault.NETWORK;
        return transientHttp(code)?Fault.NETWORK:Fault.FINAL;
    }
    static boolean direct(boolean ticketDenied,int attempts,boolean zidoo,boolean anonymous){
        return ticketDenied&&attempts==2&&!zidoo&&!anonymous;
    }
    static int retryMs(Fault fault,int attempts){
        if(attempts>=2||fault==Fault.FINAL)return -1;
        if(fault==Fault.NO_PICTURE)return attempts==0?1300:-1;
        if(fault==Fault.PLAYER)return attempts==0?650:1500;
        return attempts==0?350:1300;
    }
}
