package de.tvprobe;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** The MediathekViewWeb catalogue is independent of the actual broadcast feed. */
final class Broadcasters {
    private static final Map<String,Broadcasters> names=new HashMap<>();
    private static final Pattern NUMBER=Pattern.compile("^[0-9]+ (?!sat\\b)");
    private static final Pattern QUALITY=Pattern.compile("\\b(uhd|full hd|hd|sd|720p|1080i|1080p|hdtv)\\b");
    final String station,region,live;
    final String[] catalogues;
    private Broadcasters(String station,String region,String url){
        this.station=station;
        this.region=region;
        live=url.isEmpty()?"":"https://"+url;
        switch(station){
            case "ONE":case "ARD-alpha":case "tagesschau24":
                catalogues=new String[]{"ARD"};break;
            case "ZDFneo":case "ZDFinfo":case "ZDFkultur":
                catalogues=new String[]{"ZDF"};break;
            case "PHOENIX":case "KiKA":
                catalogues=new String[]{station,"ARD","ZDF"};break;
            case "ARD":case "ZDF":case "ARTE":case "3sat":
                catalogues=new String[]{station};break;
            default:
                catalogues=new String[]{station,"ARD"};
        }
    }
    private static String key(String name){
        if(name==null)return "";
        String n=QUALITY.matcher(ReplayRules.norm(name)).replaceAll(" ").trim();
        return NUMBER.matcher(n).replaceFirst("").replace(" ","");
    }
    static Broadcasters lookup(String name){
        String n=key(name);
        Broadcasters match=names.get(n);
        if(match==null&&n.endsWith("hd"))match=names.get(n.substring(0,n.length()-2));
        return match;
    }
    boolean accepts(String catalogue,String label){
        Broadcasters row=lookup(label);
        if(row==null)return false;
        if(station.equals(row.station))
            return region.isEmpty()||row.region.isEmpty()||row==this;
        if(!row.station.equals(catalogue))return false;
        for(String allowed:catalogues)if(allowed.equals(catalogue))return true;
        return false;
    }
    // The index sometimes has one WDR (or NDR etc.) entry for several local editions.
    // Check regional labels only on local programmes, not on documentaries about a city.
    boolean correctRegion(String title,String topic){
        if(region.isEmpty())return true;
        String text=" "+ReplayRules.norm(title+" "+topic)+" ";
        switch(station){
            case "WDR":
                if(!text.contains(" lokalzeit "))return true;
                text=text.replace(" owl "," bielefeld ").replace(" ruhr "," essen ")
                    .replace(" sudwestfalen "," siegen ").replace(" bergisches land "," wuppertal ");
                return edition(text,"Aachen","Bielefeld","Bonn","Dortmund","Duisburg","Düsseldorf",
                    "Essen","Köln","Münsterland","Münster","Siegen","Wuppertal");
            case "MDR":
                if(!text.contains(" mdr ")&&!text.contains(" heute "))return true;
                if(text.contains(" sachsen anhalt "))return region.equals("Sachsen-Anhalt");
                return edition(text,"Sachsen","Thüringen");
            case "NDR":
                if(!text.contains(" journal ")&&!text.contains(" hallo ")&&!text.contains(" magazin ")
                    &&!text.contains(" schleswig holstein ")&&!text.contains(" nordmagazin "))return true;
                if(text.contains(" nordmagazin "))return region.equals("Mecklenburg-Vorpommern");
                return edition(text,"Hamburg","Niedersachsen","Schleswig-Holstein","Mecklenburg-Vorpommern");
            case "RBB":
                if(text.contains(" abendschau "))return region.equals("Berlin");
                if(text.contains(" brandenburg aktuell "))return region.equals("Brandenburg");
                return true;
            case "SWR":
                if(text.contains(" landesschau ")||text.contains(" swr aktuell "))
                    return edition(text,"Baden-Württemberg","Rheinland-Pfalz");
                return true;
            default:return true;
        }
    }
    private boolean edition(String text,String... areas){
        for(String area:areas)if(text.contains(" "+ReplayRules.norm(area)+" "))return lookup(station+area)==this;
        return true;
    }
    private static void register(Broadcasters channel,String alias){
        String key=key(alias);
        Broadcasters previous=names.put(key,channel);
        if(previous!=null&&previous!=channel)throw new IllegalStateException("Doppelter Sendername "+key);
    }
    private static void add(String channel,String url,String... aliases){
        Broadcasters item=new Broadcasters(channel,"",url);
        register(item,channel);
        for(String alias:aliases)register(item,alias);
    }
    private static void regional(String channel,String url,String... regions){
        Broadcasters item=new Broadcasters(channel,regions[0],url);
        for(String region:regions)for(String spec:new String[]{""," FS "," TV "," Fernsehen "})
            register(item,channel+spec+region);
    }
    private static String akamai(String feed){return feed.replaceFirst("/",".akamaized.net/hls/live/")+"/master.m3u8";}
    private static void local(String id,String location,String... aliases){
        regional("WDR",akamai("wdrlokalzeit/"+id+"-b/wdrlz_"+location),aliases);
    }
    static {
        add("ARD","daserste-live.ard-mcdn.de/daserste/live/hls/de/master.m3u8",
                "Das Erste","ARD Das Erste","Das Erste ARD","ARD1","Erstes Deutsches Fernsehen");
        add("ZDF",akamai("zdf-hls-15/2016498/de/high"),"Zweites Deutsches Fernsehen");
        add("ARTE","artesimulcast.akamaized.net/hls/live/2030993/artelive_de/index.m3u8",
                "ARTE.DE","arte deutsch","arte Deutschland","arte D","arte GER");
        add("3sat",akamai("zdf-hls-18/2016501/dach/veryhigh"),"DreiSat","3sat.de");
        add("ONE","mcdn-one.ard.de/ardone/hls/master.m3u8","ARD ONE","ONE ARD","Einsfestival");
        add("ARD-alpha","mcdn.br.de/br/fs/ard_alpha/hls/de/master.m3u8","BR alpha");
        add("tagesschau24",akamai("tagesschau/2020115/tagesschau/tagesschau_1"),"ARD tagesschau24","EinsExtra");
        add("ZDFneo",akamai("zdf-hls-16/2016499/de/veryhigh"),"neo","ARD ZDF neo","ZDF ARD neo","neo ZDF");
        add("ZDFinfo",akamai("zdf-hls-17/2016500/de/veryhigh"),"info","ARD ZDF info","ZDF ARD info","info ZDF","ZDFinfokanal");
        add("ZDFkultur","","ZDF Theaterkanal");
        add("PHOENIX",akamai("zdf-hls-19/2016502/de/veryhigh"),"Phönix","Phoenix ARD ZDF","ARD ZDF Phoenix");
        add("KiKA",akamai("kikageohls/2022693/livetvkika_de"),"Kinderkanal","KiKA von ARD und ZDF","ARD ZDF Kika");
        // Generic regional names resolve to the catalogue only if the local feed is ambiguous.
        add("BR","","BR Fernsehen","BR FS","Bayerisches Fernsehen","Bayern Fernsehen");
        regional("BR","mcdn.br.de/br/fs/bfs_nord/hls/de/master.m3u8","Nord");
        regional("BR","mcdn.br.de/br/fs/bfs_sued/hls/de/master.m3u8","Süd","Sued");
        add("HR",akamai("hrhlsde/2024526/hrhlsde"),"hr-fernsehen","Hessen Fernsehen","Hessischer Rundfunk","hr FS");
        add("MDR","","MDR Fernsehen","MDR FS","Mitteldeutscher Rundfunk");
        regional("MDR",akamai("mdrtvsnhls/2016928/mdrtvsn"),"Sachsen","SN","Sachs");
        regional("MDR",akamai("mdrtvsahls/2016879/mdrtvsa"),"Sachsen-Anhalt","S-Anhalt","ST","SA","S-Anh","S-A");
        regional("MDR",akamai("mdrtvthhls/2016880/mdrtvth"),"Thüringen","Thueringen","Thür","TH","Thüring");
        add("NDR","","NDR Fernsehen","NDR FS","Norddeutscher Rundfunk");
        regional("NDR","mcdn.ndr.de/ndr/hls/ndr_fs/ndr_hh/master.m3u8","Hamburg","HH");
        regional("NDR","mcdn.ndr.de/ndr/hls/ndr_fs/ndr_mv/master.m3u8","Mecklenburg-Vorpommern","MV","Meckl-Vorp","Meck Pom");
        regional("NDR","mcdn.ndr.de/ndr/hls/ndr_fs/ndr_nds/master.m3u8","Niedersachsen","NDS","NS","Nieders");
        regional("NDR","mcdn.ndr.de/ndr/hls/ndr_fs/ndr_sh/master.m3u8","Schleswig-Holstein","SH","Schl Hol");
        add("Radio Bremen",akamai("rbhlslive/2020435/rbfs"),"Radio Bremen TV","Radio Bremen Fernsehen","RB TV","RB Fernsehen","RB","Bremen TV","NDR FS Bremen");
        add("RBB","","rbb Fernsehen","Rundfunk Berlin Brandenburg","rbb FS");
        regional("RBB",akamai("rbb-hls-berlin/2017824/rbb_berlin"),"Berlin","BE","Bln");
        regional("RBB",akamai("rbb-hls-brandenburg/2017825/rbb_brandenburg"),"Brandenburg","BB","Brbg","Brdbg","Brandenb");
        add("SR","srfs.akamaized.net/hls/live/689649/srfsgeo/index.m3u8","SR Fernsehen","SR FS","Saarländischer Rundfunk","SR Saarland");
        add("SWR","","SWR Fernsehen","SWR FS","Südwest Fernsehen","Südwestrundfunk");
        regional("SWR",akamai("swrbwd-hls/2018672/swrbwd"),"BW","Baden-Württemberg","Baden-Wuerttemberg","Baden-Württ");
        regional("SWR",akamai("swrrpd-hls/2018676/swrrpd"),"RP","RLP","Rheinland-Pfalz","Rheinl Pfalz");
        add("WDR","wdrfs247.akamaized.net/hls/live/681509/wdr_msl4_fs247/index.m3u8",
                "WDR Fernsehen","WDR FS","WDR TV","WDR NRW","Westdeutscher Rundfunk");
        local("2018019","aachen","Aachen","AC");
        local("2018026","bielefeld","Bielefeld","BI","OWL");
        local("2018021","bonn","Bonn","BN");
        local("2018022","dortmund","Dortmund","DO");
        local("2018024","duisburg","Duisburg","DU");
        local("2018023","duesseldorf","Düsseldorf","Duesseldorf","D","Düsseld","D'dorf");
        local("2018027","essen","Essen","E","Ruhr");
        local("2023550","koeln","Köln","Koeln","K");
        local("2018025","muensterland","Münster","Muenster","MS","Münsterland","Muensterland");
        local("2018020","siegen","Siegen","SI","Südwestfalen");
        local("2018028","wuppertal","Wuppertal","W","Bergisches Land");
    }
}
