package de.tvprobe;

import static de.tvprobe.Verify.expect;

final class FeatureTests {
    private static boolean match(String title,String sub,long start,long duration,String other,String topic,long when,long length){
        return new Catalogue(title,sub,"",start,duration).score(other,topic,"",when,length,false)>0;
    }
    static void run()throws Exception{
        String hls="#EXTM3U\n#EXT-X-PROGRAM-DATE-TIME:2025-01-01T01:00:00.000+0100\n#EXTINF:6.0,\na.ts\n#EXTINF:6.0,\nb.ts\n";
        long first=1735689600000L;
        expect(ReplayRules.inspect(hls,first+5000).kind,1);
        expect(ReplayRules.inspect(hls,first-1000).kind,-1);
        expect(ReplayRules.inspect(hls,first+15000).kind,-1);
        expect(ReplayRules.inspect(hls.replace("2025","invalid"),first+5000).kind,-1);
        expect(ReplayRules.inspect("#EXTM3U\n#EXTINF:6,\npart.ts",first+5000).kind,-1);
        expect(ReplayRules.inspect(hls+"#EXT-X-ENDLIST",first).kind,0);
        expect(ReplayRules.inspect("<html>404</html>",first).kind,-1);
        expect(match("Tatort","Berlin",10000,5400,"Tatort Kiel","Tatort",10015,5350),false);
        expect(Broadcasters.lookup("Das Erste HD").station,"ARD");
        expect(Broadcasters.lookup("ZDF HD").station,"ZDF");
        expect(Broadcasters.lookup("ZDFneo HD").station,"ZDFneo");
        expect(ReplayRules.safe("https://daserste-live.ard-mcdn.de/live/master.m3u8"),true);
        expect(ReplayRules.safe("https://ard.de.example.org/a.mp4"),false);
        expect(ReplayRules.safe("https://user@ard.de/a.mp4"),false);
        expect(ReplayRules.safe("http://ard.de/a.mp4"),false);
        expect(ReplayRules.covers(10000,5000,8000),true);
        expect(ReplayRules.covers(10000,12000,8000),false);
        expect(ReplayRules.covers(10000,1000,8000),false);
        expect(match("Tatort","Berlin",10000,5400,"Berlin","Tatort",10015,5350),true);
        expect(match("Tatort","Berlin",10000,5400,"Kiel","Tatort",10015,5350),false);
        expect(match("Tatort","",10000,5400,"Tatort","",11000,5400),false);
        expect(match("Tatort","",10000,5400,"Tatort","",10004,60),false);
        expect(Picture.options(0,0),Picture.options(0));
        expect(Picture.options(0,1).contains("--deinterlace=0"),true);
        expect(Picture.options(0,2).contains("--deinterlace=-1"),true);
        for(int i=3;i<Picture.NAMES.length;i++){
            expect(Picture.options(3,i).contains("--deinterlace=1"),true);
            expect(Picture.options(3,i).contains("--deinterlace-mode="+Picture.NAMES[i]),true);
        }
        Nav n=new Nav();
        Nav.Group all=new Nav.Group("all","Alle Kanäle"),a=new Nav.Group("a","A"),b=new Nav.Group("b","B");
        for(int i=0;i<8;i++)all.ids.add(i);
        n.groups.add(all);
        n.configure(true,4,"all");
        expect(n.groups.size(),1);expect(n.onlyBouquets(),false);expect(n.focus,4);
        a.ids.add(1);a.ids.add(2);a.ids.add(4);b.ids.add(2);b.ids.add(3);b.ids.add(5);
        n.groups.add(a);n.groups.add(b);
        n.configure(true,3,"all");expect(n.onlyBouquets(),true);expect(n.groups.size(),2);
        expect(n.list().key,"b");expect(n.focus,3);expect(n.pick(n.active,1),0);
        expect(n.neighbor(5,1,true),1);
        expect(n.active,1);
        expect(n.neighbor(2,-1,true),4);
        expect(n.active,1);
        expect(n.neighbor(5,1,false),2);
        expect(n.zap(5,1,true),1);expect(n.zap(1,-1,true),5);
        expect(n.zap(5,1,false),2);expect(n.zap(2,-1,false),5);
        n.follow(1);expect(n.active,0);n.follow(3);expect(n.active,1);
        n.follow(2);expect(n.active,1);
        n.browse(0,3);n.move(1);int selected=n.commit();
        expect(selected,2);expect(n.active,0);expect(n.neighbor(selected,1,false),4);
        n.browse(1,selected);expect(n.commit(),2);expect(n.active,1);
        expect(n.neighbor(2,1,false),3);expect(n.neighbor(2,-1,false),5);
        n.follow(7);n.open(7);expect(n.gridStart(7),0);expect(n.focus,2);
        expect(n.zap(7,1,true),2);expect(n.zap(7,-1,true),5);
        n.configure(false,5,"b");expect(n.groups.get(0).key,"all");expect(n.active,2);
        n.configure(true,5,"b");n.configure(true,5,"b");expect(n.groups.size(),2);
        n.configure(false,5,"b");n.configure(false,5,"b");expect(n.groups.size(),3);
        n.configure(true,-1,"missing");expect(n.list().key,"a");expect(n.focus,1);
        expect(Playback.order(true,200L,100L)<0,true);
        expect(Playback.order(false,200L,100L)>0,true);
        expect(Playback.height(false,false),179);
        expect(Playback.height(true,false),466);
        expect(Playback.height(false,true),200);
        expect(Playback.height(true,true),487);
        for(boolean stats:new boolean[]{false,true}){
            expect(Playback.height(true,stats)-Playback.height(false,stats),Playback.DETAIL);
            for(int pixels:new int[]{720,1080,2160}){
                float scale=pixels/621f;
                int height=Math.round(Playback.height(true,stats)*scale);
                int top=(pixels-height)/2,bottom=pixels-height-top;
                expect(top>0&&Math.abs(top-bottom)<=1,true);
            }
        }
        expect(Playback.jump(1000,90000,-1,0),0L);
        expect(Playback.jump(1000,90000,1,1),11000L);
        expect(Playback.jump(1000,90000,1,5),31000L);
        expect(Playback.jump(41000,90000,1,15),89000L);
        expect(Playback.jump(41000,-1,1,15),101000L);
        expect(Playback.retryMs(Playback.http(401,true),0),350);
        expect(Playback.retryMs(Playback.http(401,false),1),1300);
        expect(Playback.retryMs(Playback.http(401,false),2),-1);
        expect(Playback.retryMs(Playback.http(403,true),0),-1);
        expect(Playback.retryMs(Playback.http(404,false),0),-1);
        expect(Playback.retryMs(Playback.Fault.PLAYER,2),-1);
        expect(Playback.retryMs(Playback.Fault.FINAL,0),-1);
        String id="a".repeat(32);
        Endpoint e=new Endpoint("https://tvh.test:443/tvh/","9981");
        expect(e.direct(id,"HD & Audio",false),e.base+"stream/channel/"+id+"?profile=HD%20%26%20Audio");
        expect(e.direct(id,"",true),e.base+"dvrfile/"+id);
        try{e.direct("../bad","",true);throw new AssertionError();}
        catch(IllegalArgumentException good){expect(true,true);}
    }
}
