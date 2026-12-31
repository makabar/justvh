package de.tvprobe;

import java.time.Instant;
import static de.tvprobe.Verify.expect;

/** Keep optimized lookups equivalent at group and playlist boundaries. */
final class LookupTests {
    static void run(){
        Nav nav=new Nav();
        Nav.Group all=new Nav.Group("all","All"),partial=new Nav.Group("odd","Odd");
        nav.groups.add(all);nav.groups.add(partial);
        for(int i=0;i<5000;i++){
            all.addStation(i);
            if(i%2==1){partial.addStation(i);partial.addStation(i);}
        }
        expect(partial.ids.size(),2500);
        for(int n:new int[]{-1,0,1,2,43,100,147,512,2049,2677,4998,4999,5000}){
            expect(all.position(n),all.ids.indexOf(n));
            expect(partial.position(n),partial.ids.indexOf(n));
        }
        nav.active=1;nav.open(1);
        nav.move(-1);expect(nav.focus,4999);
        nav.move(1);expect(nav.focus,1);
        expect(nav.neighbor(4999,1,true),0);expect(nav.active,1);
        expect(nav.zap(4999,1,true),0);expect(nav.active,0);
        expect(nav.zap(0,-1,true),4999);expect(nav.active,1);
        expect(nav.neighbor(0,-1,false),4999);
        for(int total:new int[]{1,10,101,5000}){
            for(String digits:new String[]{"0","0001","2","09","10","11","50","101","500","5000","9999","2.","0.1","999999999999"}){
                String target=Dial.normalized(digits);
                Dial.Match reference=new Dial.Match();
                for(int i=0;i<total;i++)reference.offer(target,Integer.toString(i+1),i,true);
                Dial.Match result=Dial.numbered(target,total);
                expect(result.exact,reference.exact);
                expect(result.longer,reference.longer);
            }
        }
        expect(Dial.normalized("000.12"),"0.12");
        expect(ReplayRules.norm("  Äpfel — Café  Straße  "),"apfel cafe strasse");
        expect(ReplayRules.norm("A\u0308pfel\t&\tBaum"),"apfel baum");
        expect(ReplayRules.norm(" ARTE.DE "),"arte de");
        expect(ReplayRules.norm("3sat"),"3sat");
        expect(ReplayRules.safe("https://zdf.de.invalid/watch.mp4"),false);
        expect(ReplayRules.safe("https://badzdf.de/watch.mp4"),false);
        expect(ReplayRules.safe("https://ZDF.DE:443/watch.mp4"),true);
        expect(ReplayRules.safe("https://media.zdf.de/watch.mp4"),true);
        String hls="#EXTM3U\r\n#EXT-X-VERSION:7\r\n#EXTINF:4.50,Film\r\npart1.ts\r\n"
            +"#EXT-X-PROGRAM-DATE-TIME:2026-01-03T10:00:04.500+0100\r\n#EXTINF:5.75,\r\npart2.ts\r\n";
        long start=Instant.parse("2026-01-03T09:00:00Z").toEpochMilli();
        expect(ReplayRules.inspect(hls,start+5000).kind,1);
        expect(ReplayRules.inspect(hls,start-1).kind,-1);
        expect(ReplayRules.inspect(hls,start+11000).kind,-1);
        ReplayRules.Playlist vod=ReplayRules.inspect(hls+"#EXT-X-ENDLIST",start);
        expect(vod.kind,0);expect(vod.seconds,10L);
        expect(ReplayRules.inspect(hls+"#EXTINF:2,\n#EXT-X-ENDLIST",0).kind,-1);
        expect(ReplayRules.inspect(hls.replace("part1.ts",""),start+5000).kind,-1);
        expect(ReplayRules.inspect(hls.replace("5.75","Infinity"),start+5000).kind,-1);
        expect(ReplayRules.inspect("#EXTM3U\n#EXTINF:5,\npath/#EXT-X-ENDLIST",0).kind,-1);
        StringBuilder film=new StringBuilder("#EXTM3U\n");
        for(int i=0;i<900;i++)film.append("#EXTINF:6.000,\n").append(i).append(".m4s\n");
        expect(ReplayRules.inspect(film.append("#EXT-X-ENDLIST\n").toString(),start).seconds,5400L);
    }
}
