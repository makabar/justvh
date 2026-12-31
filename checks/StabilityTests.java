package de.tvprobe;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicLong;

/** Deterministic tests. No TV, network, or Android runtime is needed. */
final class StabilityTests {
    private static int checks;
    private static void test(boolean ok){
        if(!ok)throw new AssertionError("B63 test "+(checks+1));
        checks++;
    }
    private static void playback(){
        VlcLive v=new VlcLive();
        v.output(true,0);
        test(v.delay(0)<0&&v.check(0,1)==VlcLive.Result.WAIT);
        v.output(false,20);v.stopped(500);v.stopped(2400);
        test(v.delay(2500)==20);
        test(v.check(2519,0)==VlcLive.Result.WAIT);
        test(v.check(2520,0)==VlcLive.Result.LOST);
        v=new VlcLive();
        v.playing(0);v.output(true,30);
        test(v.sample()&&v.delay(30)==160);
        test(v.check(190,2)==VlcLive.Result.READY&&v.delay(190)<0);
        v.output(false,220);v.output(true,350);
        test(!v.sample()&&v.delay(370)<0);
        v.stopped(500);v.output(true,501);
        test(v.check(3000,12)==VlcLive.Result.LOST);
        v=new VlcLive();
        v.output(true,20);v.playing(50);v.playing(720);
        test(v.check(949,0)==VlcLive.Result.WAIT);
        test(v.check(950,0)==VlcLive.Result.FALLBACK);
        v.output(false,1000);v.output(false,2500);
        test(v.check(3500,0)==VlcLive.Result.LOST);
        v=new VlcLive();v.stopped(90);v.playing(200);v.output(true,330);
        test(v.check(1100,1)==VlcLive.Result.READY);
        test(Playback.retryMs(Playback.Fault.PLAYER,0)==650);
        test(Playback.retryMs(Playback.Fault.PLAYER,1)==1500);
        test(Playback.retryMs(Playback.Fault.PLAYER,2)==-1);
        test(Playback.retryMs(Playback.Fault.NO_PICTURE,0)>0);
        test(Playback.retryMs(Playback.Fault.NO_PICTURE,1)==-1);
        test(Playback.http(401,true)==Playback.Fault.TICKET_AUTH);
        test(Playback.http(401,false)==Playback.Fault.NETWORK);
        test(Playback.http(403,true)==Playback.Fault.FINAL);
    }
    private static void release(){
        ArrayDeque<Runnable> jobs=new ArrayDeque<>();
        AtomicLong clock=new AtomicLong(100);
        ReleaseQueue q=new ReleaseQueue(jobs::addLast,clock::get);
        StringBuilder ended=new StringBuilder();
        test(q.remaining(100)==0);
        q.submit(()->ended.append('P'));q.submit(()->ended.append('L'));
        test(q.remaining(20000)>0&&ended.length()==0);
        jobs.removeFirst().run();test(q.remaining(20000)>0);
        clock.set(21000);jobs.removeFirst().run();
        test(ended.toString().equals("PL")&&q.remaining(21001)==99&&q.remaining(21100)==0);
        q.submit(()->{throw new IllegalStateException();});
        try{jobs.removeFirst().run();throw new AssertionError();}catch(IllegalStateException expected){}
        test(q.remaining(21100)==0);
        test(Zap.vlcGate(false,-1,50,false)==360);
        test(Zap.vlcGate(false,99,350,false)==560);
        test(Zap.vlcGate(false,-1,350,true)==560);
        test(Zap.vlcGate(true,-1,350,true)==440);
        int last=5000,opened=0;
        for(int seq=1;seq<=last;seq++)if(Zap.current(seq,last,true,false,true))opened++;
        test(opened==1&&!Zap.current(last,last,false,false,true));
    }
    private static void layouts(){
        for(int[] size:new int[][]{{960,540},{1280,720},{1920,1080},{2560,1440},{3840,2160}}){
            int w=size[0],h=size[1];
            float scale=Math.min(w/1104f,h/621f),s=Math.round(100*scale)/100f;
            Overlay layout=new Overlay(w,h,false,false);
            int panel=h-Math.round(38*scale)-Math.round(Overlay.MARGIN*scale)
                      -Math.round(Overlay.PILL*scale)-Math.round(Overlay.GAP*scale);
            int epg=Math.min(Math.round(42*scale),(panel-Math.round(16*scale)
                -Math.round(38*scale)-Math.round(24*scale)-Math.round(Overlay.GUIDE_INFO*scale))/10);
            int info=Math.round(Overlay.GUIDE_INFO*scale);
            int gap=Math.round(Overlay.GUIDE_GAP*scale);
            int title=Math.round(Overlay.GUIDE_TITLE*scale);
            int body=info-gap-title;
            test(gap>0&&gap<=Math.round(9*scale));
            test(gap+title/2f>Math.round(25*scale)/2f);
            test(body>=Math.round(75*scale)&&gap+title+body==Math.round(Overlay.GUIDE_INFO*scale));
            test(10*epg+Math.round(16*scale)+Math.round(38*scale)+Math.round(24*scale)+info<=panel);
            for(int count:new int[]{10,12}){
                int board=layout.listHeight-2*Math.round(8*scale)-Math.round(32*scale)-Math.round(6*scale);
                float list=Overlay.piconHeight(s,board/(float)count);
                test(list==layout.listPiconHeight(count));
                test(list>0&&epg>0&&Math.min(list,epg)<=epg);
                test(Overlay.piconWidth(s)==51*s&&51*s<=Math.round(90*scale));
            }
        }
    }
    private static void laundry(){
        test(LaundryMessage.applies("laundry",false,"",false));
        for(String icon:new String[]{"garage","doorbell","dishwasher","water","info",null})
            test(!LaundryMessage.applies(icon,false,"",false));
        test(!LaundryMessage.applies("laundry",true,"",false));
        test(!LaundryMessage.applies("laundry",false,"live",false));
        test(!LaundryMessage.applies("laundry",false,"",true));
        String sample="Waschprogramm gestartet.\nBaumwolle · 40 °C\nDauer ca. 15 Min.\nRestzeit ca. 9 Min.\nFertig gegen 20:40 Uhr";
        test(sample.equals(LaundryMessage.lines(sample)));
        test(sample.equals(LaundryMessage.lines("\r\n "+sample.replace("\n"," \r\n\n ")+"\n")));
        test(LaundryMessage.lines(" \n \r").isEmpty());
        test(LaundryMessage.lines("Die Wäsche ist fertig.").equals("Die Wäsche ist fertig."));
        test(LaundryMessage.MAX_LINES>=sample.split("\n").length+2);
        for(int width:new int[]{220,276,331,386,441})
            test(width-2*LaundryMessage.inset(width<270)>=190);
    }
    private static void idleTimers(){
        for(String page:new String[]{"menu","settings","sub","programMenu","audio","sleep"})
            test(PanelIdle.MENU.equals(PanelIdle.key(page)));
        for(String page:new String[]{"grid","gridDrop","schedule","event"})
            test(PanelIdle.EPG.equals(PanelIdle.key(page)));
        for(String page:new String[]{"live","channels","tools","setup","edit","saving","confirm","phone","record","archive","transport"})
            test(PanelIdle.key(page)==null);
        PanelIdle timer=new PanelIdle();
        for(String key:new String[]{PanelIdle.MENU,PanelIdle.EPG}){
            test(!key.equals("listSec"));
            timer.open(PanelIdle.DEFAULT,1200);
            test(!timer.expired(61199)&&timer.expired(61200));
            timer.interact(61199);
            test(!timer.expired(61200)&&!timer.expired(121198));
            long anchor=timer.anchor(108000);
            timer.clear();
            test(!timer.expired(121199));
            timer.open(60,anchor);
            test(timer.expired(121199));
            timer.open(0,0);
            test(!timer.enabled()&&!timer.expired(Long.MAX_VALUE));
        }
        test(!PanelIdle.MENU.equals(PanelIdle.EPG));
        test(PanelIdle.valid(-1)==60&&PanelIdle.valid(7)==60&&PanelIdle.valid(305)==60);
        test(PanelIdle.next(300,1)==0&&PanelIdle.next(0,-1)==300);
        for(int seconds=5;seconds<=300;seconds+=5){
            timer.open(seconds,999);
            test(timer.deadline()==999+1000L*seconds);
            test(PanelIdle.next(seconds,-1)==seconds-5);
        }
    }
    public static void main(String[] args){
        playback();release();layouts();laundry();idleTimers();
        SmartAction.Permit p=new SmartAction.Permit(3000);
        test(p.valid(2999)&&!p.valid(3000));p.cancel();test(!p.valid(2000));
        System.out.println("OK: "+checks+" B63 playback, release, laundry, popup, guide, picon and timeout checks");
    }
}
