package de.tvprobe;

import static de.tvprobe.Verify.expect;
import java.util.HashSet;

final class StationTests {
    private static boolean arteAiring(String title,String sub,long at,long length,String name,String detail,long start,long seconds){
        return new Catalogue(title,sub,"",at,length).scheduleScore(name,detail,"",start,seconds)>0;
    }
    private static void offer(Catalogue.Best b,int i,int rank,String name,String topic,long stamp){
        b.offer(i,rank,ReplayRules.norm(Catalogue.stripVersion(name))+"|"+ReplayRules.norm(topic)+"|"+stamp);
    }
    private static void route(String name,String primary,String path){
        Broadcasters ch=Broadcasters.lookup(name);
        if(ch==null)throw new AssertionError("Unbekannt: "+name);
        expect(ch.catalogues[0],primary);
        expect(ch.accepts(primary,primary),true);
        expect(ch.accepts(primary,name),true);
        if(path.isEmpty())expect(ch.live,"");
        else{
            if(!ch.live.contains(path))throw new AssertionError(name+" / "+ch.live);
            expect(ReplayRules.safe(ch.live),true);
        }
        if(!ch.station.equals("ARD"))expect(ch.live.contains("daserste-live"),false);
        if(!ch.station.equals("ZDF"))expect(ch.live.contains("zdf-hls-15."),false);
    }
    static void run(){
        vodAndArchive();
        arteReplay();
        replaySelection();
        route("Das Erste HD","ARD","daserste-live.");
        route("ZDF HD","ZDF","zdf-hls-15.");
        route("ARTE.DE","ARTE","artelive_de");
        route("arte HD","ARTE","artelive_de");
        route("3sat HD","3sat","2016501");
        route("3 SAT","3sat","2016501");
        route("ARD-alpha HD","ARD","ard_alpha");
        route("tagesschau 24 HD","ARD","2020115");
        route("ONE HD","ARD","mcdn-one.");
        route("ZDFneo HD","ZDF","2016499");
        route("ZDF info HD","ZDF","2016500");
        route("ARD ZDF Neo","ZDF","2016499");
        route("Info HD","ZDF","2016500");
        route("ZDFkultur","ZDF","");
        route("phoenix HD","PHOENIX","2016502");
        route("KiKA HD","KiKA","livetvkika_de");
        route("BR Fernsehen Nord HD","BR","bfs_nord");
        route("BR Fernsehen Süd HD","BR","bfs_sued");
        route("BR FS Sued","BR","bfs_sued");
        route("hr-fernsehen HD","HR","hrhlsde");
        route("Radio Bremen TV HD","Radio Bremen","rbfs");
        route("SR Fernsehen HD","SR","srfsgeo");
        route("NDR FS HH HD","NDR","ndr_hh");
        route("NDR FS NDS HD","NDR","ndr_nds");
        route("NDR FS SH HD","NDR","ndr_sh");
        route("NDR Fernsehen Mecklenburg-Vorpommern HD","NDR","ndr_mv");
        route("rbb Fernsehen Berlin HD","RBB","rbb_berlin");
        route("rbb Brandenburg HD","RBB","rbb_brandenburg");
        route("MDR S-Anhalt HD","MDR","mdrtvsa");
        route("MDR Thüringen HD","MDR","mdrtvth");
        route("MDR Sachsen HD","MDR","mdrtvsn");
        route("SWR Fernsehen Baden-Württemberg HD","SWR","swrbwd");
        route("SWR RP HD","SWR","swrrpd");
        route("NDR HD","NDR","");
        route("rbb","RBB","");
        route("WDR HD","WDR","wdrfs247.");
        HashSet<String> feeds=new HashSet<>();
        for(String city:new String[]{"Aachen","Bielefeld","Bonn","Dortmund","Duisburg","Düsseldorf","Essen","Köln","Münster","Siegen","Wuppertal"}){
            String name="WDR HD "+city;
            route(name,"WDR","wdrlz_");
            Broadcasters ch=Broadcasters.lookup(name);
            expect(feeds.add(ch.live),true);
            expect(ch.correctRegion("Lokalzeit aus "+city,"WDR"),true);
            expect(ch.correctRegion("Lokalzeit aus Köln","WDR"),city.equals("Köln"));
            expect(ch.accepts("WDR","WDR Fernsehen"),true);
            expect(ch.accepts("WDR","WDR HD Aachen"),city.equals("Aachen"));
        }
        expect(Broadcasters.lookup("ZDFneo").accepts("ZDF","ZDFinfo"),false);
        expect(Broadcasters.lookup("ZDFinfo").accepts("ZDF","ARD"),false);
        expect(Broadcasters.lookup("ONE").accepts("ARD","tagesschau24"),false);
        expect(Broadcasters.lookup("ARTE HD").accepts("ARTE","ARTE.DE"),true);
        expect(Broadcasters.lookup("ARTE HD").accepts("ARTE","ARTE.FR"),false);
        expect(Broadcasters.lookup("NDR HH").accepts("ARD","ARD"),true);
        expect(Broadcasters.lookup("NDR HH").correctRegion("Hallo Niedersachsen","NDR"),false);
        expect(Broadcasters.lookup("NDR MV").correctRegion("Nordmagazin","NDR"),true);
        expect(Broadcasters.lookup("rbb Brandenburg").correctRegion("Abendschau","rbb"),false);
        expect(Broadcasters.lookup("MDR Sachsen").correctRegion("MDR Sachsen-Anhalt heute","MDR"),false);
        expect(Broadcasters.lookup("SWR RP").correctRegion("SWR Aktuell Baden-Württemberg","SWR"),false);
        for(String name:new String[]{"KiKA","phoenix"}){
            expect(Broadcasters.lookup(name).accepts("ARD","ARD"),true);
            expect(Broadcasters.lookup(name).accepts("ZDF","ZDF"),true);
        }
        for(String other:new String[]{"",null,"WDR 2","hr3","SRF 1","NDR 2","rbb24 Inforadio","ONE Russia","ARTE FR","ZDF Werbekanal","RTL","VOX","BR24","ZDFneo Comedy","ARD Radio"}){
            if(Broadcasters.lookup(other)!=null)throw new AssertionError("Falsch zugeordnet: "+other);
            expect(true,true);
        }
        for(String domain:new String[]{"arte.tv","3sat.de","kika.de","phoenix.de","sr-mediathek.de","tagesschau.de"}){
            expect(ReplayRules.safe("https://vod."+domain+"/film.mp4"),true);
            expect(ReplayRules.safe("https://"+domain+".example.invalid/film.mp4"),false);
        }
    }
    private static void vodAndArchive(){
        String text="Professor Hansen erforscht seltene Pflanzen zwischen Felsen entlang einsamer Bergpfade.";
        Catalogue item=new Catalogue("Wissen","Das rote Fahrrad",text,200000,1800);
        expect(item.score("Das rote Fahrrad","Wissen","",100000,1780,false)>0,true);
        expect(item.score("Das blaue Fahrrad","Wissen","",100000,1780,false),0);
        expect(item.score("Wissen","Wissen",text,100000,1780,false)>0,true);
        expect(item.score("Wissen","Wissen","",100000,1780,false),0);
        expect(item.score("Trailer","Wissen",text,200000,60,false),0);
        expect(item.score("Das rote Fahrrad","Fremde Reihe","",200000,1780,false),0);
        expect(item.score("Wissen Livestream","Wissen",text,200000,1800,false),0);
        expect(item.score("Das rote Fahrrad","Wissen","",200000000000L+1,1800,false)>0,true);
        Catalogue daily=new Catalogue("heute","","",200000,1200);
        expect(daily.score("heute","heute","",113600,1200,false),0);
        expect(daily.score("heute","heute","",200000,1200,false)>0,true);
        Catalogue episode=new Catalogue("Wissen","Folge 5","",200000,1800);
        expect(episode.score("Wissen Folge 6","Wissen","",200000,1800,false),0);
        Catalogue film=new Catalogue("Der Sternenwanderer","","",200000,7200);
        expect(film.score("Der Sternenwanderer","Spielfilme","",100000,7130,false)>0,true);
        expect(film.score("Der Sternenwanderer","Spielfilme","",100000,6100,false),0);
        Catalogue.Best b=new Catalogue.Best();
        offer(b,0,55,"A","B",20000);expect(b.choice(),0);
        offer(b,1,55,"C","B",10000);expect(b.choice(),-1);
        offer(b,2,110,"D","B",30000);expect(b.choice(),2);
        offer(b,3,110,"D","B",30000);expect(b.choice(),2);
        expect(Playback.archiveTab(0,-1),2);
        expect(Playback.archiveTab(0,1),1);
        expect(Playback.archiveTab(1,-1),0);
        expect(Playback.archiveTab(2,1),0);
        for(int i=0;i<3;i++){
            expect(Playback.archiveTab(Playback.archiveTab(i,1),-1),i);
        }
        expect(Playback.includeRecording(0,false),true);
        expect(Playback.includeRecording(1,false),true);
        expect(Playback.includeRecording(1,true),false);
        expect(Playback.includeRecording(2,false),false);
        expect(Playback.includeRecording(2,true),true);
    }
    private static void replaySelection(){
        long start=1798624800L;
        Catalogue series=new Catalogue("Küchen der Welt","Florenz und der Zuccotto","",start,1800);
        expect(series.scheduleScore("Küchen der Welt","Florenz und der Zuccotto","",start+45,1802)>0,true);
        expect(series.scheduleScore("Küchen der Welt","Napoli und die Pizza","",start,1802),0);
        expect(series.scheduleScore("Küchen der Welt","Florenz und der Zuccotto","",start-1800,1802),0);
        expect(new Catalogue("Küchen der Welt – Florenz und der Zuccotto","","",start,1800)
            .scheduleScore("Küchen der Welt","Napoli und die Pizza","",start,1800),0);
        expect(new Catalogue("Fernreisen (1/3)","","",start,1800)
            .scheduleScore("Fernreisen","Folge 2","",start,1800),0);
        expect(new Catalogue("Re:","Veränderungen im Norden","",start,1800)
            .scheduleScore("Re: Veränderungen im Norden","","",start,1799)>0,true);
        expect(new Catalogue("Re:","","",start,1800)
            .scheduleScore("Re: Veränderungen im Norden","","",start,1799)>0,true);
        expect(new Catalogue("Re:","","",start,1800)
            .scheduleScore("Re: Veränderungen im Norden","","",start+180,1799),0);
        expect(new Catalogue("Reihe S02E03","","",start,1800)
            .score("Reihe S01E03","Reihe","",start,1800,false),0);
        expect(new Catalogue("heute","","",start,1200).score("heute show","Comedy","",start,1200,false),0);
        Catalogue longSlot=new Catalogue("Bergwelten","Schnee und Eis","",start,3600);
        expect(longSlot.scheduleScore("Bergwelten","Schnee und Eis","",start,2572)>0,true);
        expect(longSlot.score("Bergwelten","Schnee und Eis","",start,2572,false),0);
        expect(longSlot.scheduleScore("Bergwelten","Schnee und Eis","",start,120),0);
        expect(longSlot.scheduleScore("Bergwelten","Schnee und Eis","",start-180,2572),0);
        expect(longSlot.scheduleScore("Bergwelten","Ferien am Strand","",start,2572),0);
        expect(new Catalogue("Reisebilder","","",start,2700).scheduleScore("Reisebilder","Island","",start,619)>0,true);
        expect(Catalogue.runtime(300,186,true),true);
        expect(Catalogue.runtime(300,50,true),false);
        expect(Catalogue.runtime(3600,Long.MAX_VALUE,true),false);
        expect(Catalogue.runtime(1800,0,false),false);
        expect(Catalogue.queries("https://example.invalid/ - private","",true).isEmpty(),true);
        expect(Catalogue.queries("Berichte","autor@example.invalid",true).size(),1);
        Catalogue.Best b=new Catalogue.Best();
        offer(b,0,100,"Firma am Meer","Reihe",start);
        offer(b,1,100,"Firma am Meer (mit Untertiteln)","Reihe",start);
        expect(b.choice(),0);
        offer(b,2,100,"Film im Wald","Reihe",start);
        expect(b.choice(),-1);
        offer(b,3,105,"Film im Wald","Reihe",start);
        expect(b.choice(),3);
        String vod="#EXTM3U\n#EXTINF:12,\npart.ts\n#EXT-X-ENDLIST\n";
        expect(ReplayRules.inspect(vod,1).kind,0);
        expect(ReplayRules.inspect("\ufeff"+vod,1).kind,0);
        expect(ReplayRules.inspect(vod,1).seconds,12L);
        expect(ReplayRules.inspect(vod.replace("12","NaN"),1).kind,-1);
        expect(ReplayRules.inspect(vod.replace("part.ts",""),1).kind,-1);
        expect(ReplayRules.inspect(vod.replace("12","0"),1).kind,-1);
        expect(ReplayRules.inspect(vod.replace("#EXT-X-ENDLIST",""),1).kind,-1);
        expect(ReplayRules.safe("https://arte.tv@www.arte.tv/video.mp4"),false);
        expect(ReplayRules.safe("https://www.arte.tv:81/video.mp4"),false);
    }
    private static void arteReplay(){
        // Simulated catalogue data. No service access during tests.
        String tv="Vatikanstadt – Ein Hauch von Ewigkeit";
        String web="Vatikanstadt. Ein Hauch von Ewigkeit";
        expect(arteAiring(tv,"",200000,5400,"Vatikanstadt","Ein Hauch von Ewigkeit",200060,5297),true);
        expect(arteAiring("Zu Tisch","",200000,1500,"Zu Tisch","Nordsee",200000,1565),true);
        expect(arteAiring("Andere Sendung","",200000,1500,"Zu Tisch","Nordsee",200000,1565),false);
        expect(arteAiring("Stadt Land Kunst","",200000,2700,"Stadt Land Kunst","",197300,2711),false);
        expect(arteAiring("Film","",200000,5400,"Film","",200000,120),false);
        expect(arteAiring("Reise (1/2)","",200000,2700,"Reise (2/2)","",200000,2720),false);
        expect(arteAiring("Serie","Folge 4",200000,1500,"Serie","Folge 7",200000,1500),false);
        Catalogue film=new Catalogue(tv,"","",200000,5400);
        expect(film.score(web,web,"",113600,5460,true)>0,true);
        expect(film.score(web,web,"",113600,5460,false),0);
        expect(film.score(web,web,"",113600,2800,true),0);
        expect(film.score(web+" Trailer",web,"",200000,5400,true),0);
        expect(film.score("Ein Hauch von Ewigkeit","Vatikanstadt","",113600,5460,true)>0,true);
        expect(film.score("Ein Hauch von Ewigkeit","Andere Reihe","",113600,5460,true),0);
        expect(new Catalogue(tv,"Deutschland 2020","",200000,5400).score(web,web,"",100000,5460,true)>0,true);
        expect(new Catalogue(tv,"Das andere Rom","",200000,5400).score(web,web,"",100000,5460,true),0);
        expect(new Catalogue("Naturwelten (1/2)","Der hohe Norden","",200000,2700)
                .score("Naturwelten (2/2) Der hohe Norden","Naturwelten (1/2)","",200000,2690,true),0);
        expect(Catalogue.queries(tv,"",true).size(),3);
        expect(Catalogue.queries(tv,"",false).size(),1);
        expect(Catalogue.queries(tv,"Ein Hauch von Ewigkeit",true).size(),3);
        expect(Catalogue.queries(web,"",true).contains("Vatikanstadt"),true);
        expect(Catalogue.queries("Unsere Erde (1/2)","",true).contains("Unsere Erde"),true);
        expect(ReplayRules.retryMs(1),20000L);
        expect(ReplayRules.retryMs(2),45000L);
        expect(ReplayRules.retryMs(3),90000L);
        expect(ReplayRules.keepOffer(true,true,false,true,false,0),true);
        expect(ReplayRules.keepOffer(true,true,false,false,true,1),true);
        expect(ReplayRules.keepOffer(true,true,false,true,false,2),false);
        expect(ReplayRules.keepOffer(false,true,false,true,false,0),false);
        expect(ReplayRules.keepOffer(true,false,false,true,false,0),false);
        expect(ReplayRules.keepOffer(true,true,true,true,false,0),false);
        expect(ReplayRules.keepOffer(true,true,false,false,false,0),false);
    }
}
