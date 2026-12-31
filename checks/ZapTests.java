package de.tvprobe;

final class ZapTests {
    static int checks;
    static void test(boolean ok){
        if(!ok)throw new AssertionError("Live switch check "+checks);
        checks++;
    }
    public static void main(String[] args){
        test(Zap.START_MS>0&&Zap.START_MS<Zap.REBUFFER_MS&&Zap.REBUFFER_MS<=5000);
        test(!Zap.reveal(true,true,false));test(!Zap.reveal(true,false,true));
        test(Zap.reveal(true,true,true));test(Zap.reveal(false,true,false));
        test(!Zap.reveal(false,false,false));
        test(Zap.delay(false,-1,50)==0);
        test(Zap.delay(false,1000,1130)==150);
        test(Zap.delay(false,1000,1229)==150);
        test(Zap.delay(false,1000,1230)==0);
        test(Zap.delay(false,1000,999)==0);
        test(Zap.delay(true,100,650)==440);
        test(Zap.delay(true,100,101)==440);
        for(int i=0;i<64;i++){
            boolean allowed=Zap.reusable((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0,(i&16)!=0,(i&32)!=0);
            test(allowed==(i==31));
        }
        // Count actual request slots if pending follow-up work is cancelled.
        int requests=0;long prev=-1,due=-1;
        for(int now:new int[]{100,230,360}){
            if(due>=0&&due<=now)requests++;
            int delay=Zap.delay(false,prev,now);prev=now;
            due=delay==0?-1:now+delay;
            if(delay==0)requests++;
        }
        test(requests==1&&due==510);
        test(Zap.ticketDelay(true,false,1000,1849)==180);
        test(Zap.ticketDelay(true,false,1000,1850)==0);
        test(Zap.gate(true,false,-1,50,false)==280);
        test(Zap.gate(true,false,-1,50,true)==440);
        test(Zap.gate(true,true,50,100,false)==440);
        test(Zap.remaining(100,300)==0);
        test(Zap.remaining(300,100)==200);
        test(Zap.LIVE_TARGET_BYTES==16*1024*1024);
        for(int mask=0;mask<16;mask++){
            boolean accepted=Zap.current((mask&1)==0?4:5,5,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0);
            test(accepted==(mask==11));
        }
        // Three steps from an already playing channel. Compare delayed and
        // immediate tickets, queued key presses, and losing the foreground.
        for(int gap:new int[]{50,120,180,230,250,275}){
            for(int latency:new int[]{1,50,150,300,800}){
                long last=-1,openAt=-1;
                int starts=0;
                for(int i=0;i<3;i++){
                    long when=1000+i*gap;
                    if(openAt>=0&&openAt<=when)starts++;
                    int hold=Zap.gate(true,false,last,when,openAt>when);
                    openAt=when+Math.max(hold,Zap.ticketDelay(true,false,last,when)+latency);
                    last=when;
                }
                test(starts==0);
                test(openAt==last+Math.max(440,180+latency));
            }
        }
        test(!Zap.current(7,8,true,false,true));
        test(!Zap.current(8,8,false,false,true));
        test(!Zap.current(8,8,true,true,true));
        test(Zap.current(8,8,true,false,true));
        test(Zap.gate(false,false,-1,50,false)==0);
        test(Zap.gate(false,true,100,150,true)==0);
        test(Zap.ticketDelay(false,false,100,220)==150);
        test(Zap.ticketDelay(false,false,100,340)==0);
        test(Zap.ticketDelay(true,true,100,340)==440);
        Zap z=new Zap(170,200);
        z.teardown=80;z.queued=204;z.ticketStart=205;z.ticketEnd=255;z.playerStart=283;
        test(z.total(830)==660);test(Zap.ms(z.input,z.begin)==30);
        test(z.timing(830).equals("timing_1_50_28_547"));
        test(z.timing(975).equals("timing_1_50_28_692"));
        test(new Zap(0,200).timing(230).equals("timing_-1_-1_-1_-1"));
        for(int mask=0;mask<8;mask++){
            boolean denied=(mask&1)!=0,zidoo=(mask&2)!=0,anonymous=(mask&4)!=0;
            test(!Playback.direct(denied,1,zidoo,anonymous));
            test(Playback.direct(denied,2,zidoo,anonymous)==(mask==1));
        }
        test(new Zap(0,200).total(300)==100);
        test(new Zap(400,200).total(300)==100);
        test(Zap.ms(-1,500)==-1);test(Zap.ms(250,220)==-1);
        System.out.println("OK: "+checks+" live switch checks");
    }
}
