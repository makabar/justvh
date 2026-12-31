package de.tvprobe;

/** One instance per live tune. All times are elapsedRealtime milliseconds. */
final class VlcLive {
    enum Result { WAIT, READY, FALLBACK, LOST }
    private boolean playing,output,confirmed;
    private long together=-1,missing=-1;
    private static final long GRACE=2500, STABLE=900;
    void playing(long now){playing=true;update(now);}
    void output(boolean present,long now){
        if(!present&&output&&missing<0)missing=now;
        output=present;
        update(now);
    }
    void stopped(long now){
        if(missing<0)missing=now;
        output=false;playing=false;update(now);
    }
    private void update(long now){
        if(playing&&output){
            if(together<0)together=now;
            missing=-1;
        }else together=-1;
    }
    boolean sample(){return !confirmed&&together>=0;}
    long delay(long now){
        if(missing>=0)return Math.max(0,missing+GRACE-now);
        if(!sample())return -1;
        return Math.max(0,Math.min(160,together+STABLE-now));
    }
    Result check(long now,int displayed){
        if(missing>=0&&now-missing>=GRACE)return Result.LOST;
        if(!sample()||(displayed<=0&&now-together<STABLE))return Result.WAIT;
        // Some direct hardware outputs do not update displayedPictures.
        confirmed=true;
        return displayed>0?Result.READY:Result.FALLBACK;
    }
}
