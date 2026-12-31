package de.tvprobe;

import static de.tvprobe.Verify.expect;

final class UpdateTests {
    static void run() {
        testReplay();
        for(int[] res:new int[][]{{960,540},{1280,720},{1366,768},{1920,1080},{3840,2160}}){
            int w=res[0],h=res[1];
            float scale=Math.min(w/1104f,h/621f);
            int header=Math.round(Overlay.HEADING*scale);
            int footer=Math.round(Overlay.PILL*scale);
            int gap=Math.round(Overlay.GAP*scale);
            int margin=Math.round(Overlay.MARGIN*scale);
            Overlay list=new Overlay(w,h,false,false);
            int table=Math.round(Overlay.PANEL*scale);
            expect(table+gap+footer+2*margin<=h,true);
            expect(list.clockTop+list.pill+gap,list.listTop);
            expect(list.listTop+list.listHeight+gap+footer+margin<=h,true);
            int rows=list.listHeight-2*Math.round(Overlay.LIST_PAD*scale)-header-Math.round(Overlay.HEADER_GAP*scale);
            expect(rows/10f>=42*scale,true);
            expect(rows/12f>=35*scale,true);
            for(int width:new int[]{w*94/100, Math.round(582*scale)}){
                int inner=width-2*Math.round(16*scale);
                int between=Math.round(10*scale);
                int side=Overlay.sideWidth(inner,between);
                int center=inner-2*(side+between);
                int usable=inner-2*between;
                expect(side>=Math.round(150*scale),true);
                expect(Math.abs(side-.29f*usable)<=.5f,true);
                expect(Math.abs(center-.42f*usable)<=1.01f,true);
                expect(side<Math.round(.32f*usable),true);
                expect(center>side,true);
                expect(2*(side+between)+center,inner);
                for(boolean right:new boolean[]{false,true}){
                    float disk=Overlay.arrowCenter(side,footer,right);
                    float label=Overlay.labelCenter(side,footer,right);
                    expect(right?disk+footer*.5f:disk-footer*.5f,right?(float)side:0f);
                    expect(right?label<disk:label>disk,true);
                    expect(Math.abs(label-disk),side*.5f);
                }
            }
            for(boolean more:new boolean[]{false,true})for(boolean stats:new boolean[]{false,true}){
                Overlay o=new Overlay(w,h,more,stats);
                expect(o.clockTop,list.clockTop);
                expect(o.left+o.width,list.left+list.width);
                expect(o.pill,list.pill);
                expect(o.pill,Math.round(32*.81f*Math.min(w/1104f,h/621f)));
                expect(o.left>0&&Math.abs(w-o.width-2*o.left)<=1,true);
                expect(o.clockTop>=Math.round(h*.05f)&&o.clockTop+o.pill<o.top,true);
                expect(o.clockTop+o.pill+Math.round(scale*5)<o.top,true);
                expect(o.below>o.top+o.height&&o.below+o.pill<h,true);
                if(!more){
                    expect(o.above+o.pill<o.top,true);
                    expect(o.top-o.above-o.pill,o.below-o.top-o.height);
                    expect(o.below+o.pill,h-Math.round(30*h/621f));
                }else expect(Math.abs(h-2*o.top-o.height)<=1,true);
            }
        }
        expect(Math.abs(Overlay.TITLE/27f-.85f)<1e-5,true);
        expect(Math.abs(Overlay.META/16f-1.1f)<1e-5,true);
        expect(Overlay.transparency(-1,true),0);
        expect(Overlay.transparency(-1,false),6);
        expect(Overlay.transparency(28,true),28);
        expect(Overlay.transparency(80,false),60);
        expect(Overlay.alpha(0,false),255);expect(Overlay.alpha(0,true),255);
        expect(Overlay.alpha(6,false),240);expect(Overlay.alpha(60,false),102);
        for(int p=1;p<=60;p++){
            expect(Overlay.alpha(p,false)<Overlay.alpha(p-1,false),true);
            expect(Overlay.alpha(p,true)<=Overlay.alpha(p,false),true);
            expect(Overlay.alpha(p,true)>=89,true);
        }
        Nav nav=new Nav();
        for(String name:new String[]{"Favoriten","Sport","Ein sehr langer Titel für die dritte Gruppe"}){
            Nav.Group group=new Nav.Group(name,name);
            group.ids.add(nav.groups.size());nav.groups.add(group);
            if(nav.groups.size()==1)expect(nav.adjacentTitle(-1),"");
        }
        nav.open(0);
        expect(nav.adjacentTitle(-1),nav.groups.get(2).title);
        expect(nav.adjacentTitle(1),"Sport");
        nav.browse(2,0);
        expect(nav.adjacentTitle(1),"Favoriten");
        expect(nav.adjacentTitle(-1),"Sport");
        expect(nav.view,2);expect(nav.active,0);
        expect(Overlay.canStart("info",true,true),true);
        expect(Overlay.canStart("detail",true,true),true);
        expect(Overlay.canStart("detail",false,true),false);
        expect(Overlay.canStart("detail",true,false),false);
        expect(Overlay.canStart("movieDetail",true,true),false);
        expect(Overlay.canStart("archive",true,true),false);
        expect(Overlay.focusReplay(true,false,1),true);
        expect(Overlay.focusReplay(true,true,1),false);
        expect(Overlay.focusReplay(true,false,-1),false);
        expect(Overlay.focusReplay(false,false,1),false);
        expect(Playback.keepNext(10,10,5200,5200,6600,5050),true);
        expect(Playback.keepNext(10,20,5200,5200,6600,5050),false);
        expect(Playback.keepNext(0,0,5200,5200,6600,5050),false);
        expect(Playback.keepNext(10,10,5200,5201,6600,5050),false);
        expect(Playback.keepNext(10,10,5200,5200,6600,6600),false);
        for(String url:new String[]{"file:///a.ts","http://ard.de/test","https://example.org/a",
            "https://foo.ard.de:9999/x","https://ard.de@evil.invalid/video","https://127.0.0.1/a.ts",
            "https://ard.de.attacker.invalid/a.ts"}) expect(ReplayRules.safe(url),false);
        expect(ReplayRules.safe("https://daserste-live.ard-mcdn.de/live/part.ts"),true);
    }
    static void testReplay(){
        for(String page:new String[]{"live","menu","channels","settings","grid","audio","archive","transport","detail","info"}){
            expect(Overlay.showReplayHint(page,false,true),page.equals("info")||page.equals("detail"));
            expect(Overlay.showReplayHint(page,true,true),false);
            expect(Overlay.showReplayHint(page,false,false),false);
        }
        Overlay.Fade fade=new Overlay.Fade();
        int[] closes={0};
        Runnable close=()->{fade.cancel();closes[0]++;};
        Runnable stale=fade.begin(close);
        expect(fade.active(),true);
        fade.cancel();
        Runnable next=fade.begin(close);
        stale.run();expect(closes[0],0);
        next.run();next.run();expect(closes[0],1);
        expect(fade.active(),false);
        Runnable timeout=fade.begin(close);
        timeout.run();stale.run();expect(closes[0],2);
        expect(ReplayRules.inspect("#EXTM3U\n#EXTINF:12,\na.ts\n#EXT-X-ENDLIST",1000).seconds,12L);
        expect(ReplayRules.inspect("",1000).kind,-1);
        expect(ReplayRules.available(3600000,1800000,2400000),600000L);
        expect(ReplayRules.available(3600000,-300000,2400000),2700000L);
        expect(ReplayRules.available(3600000,-300000,4000000),3600000L);
        expect(ReplayRules.available(3600000,0,-1),0L);
        expect(ReplayRules.available(3600000,90000,60000),0L);
        expect(ReplayRules.seekable(0,-300000,2700000),300000L);
        expect(ReplayRules.seekable(2900000,-300000,2700000),2699000L);
        expect(ReplayRules.seekable(10000,30000,45000),10000L);
        expect(ReplayRules.canResume(0,2000,3600000,12000),true);
        expect(ReplayRules.canResume(0,-300,3600000,12000),false);
        expect(ReplayRules.canResume(8000,-3000,3600000,12000),true);
        expect(ReplayRules.canResume(15000,-3000,3600000,12000),false);
        expect(ReplayRules.canResume(3600000,-3000,3600000,3700000),false);
        expect(Broadcasters.lookup("Das Erste (ARD) HD").station,"ARD");
    }
}
