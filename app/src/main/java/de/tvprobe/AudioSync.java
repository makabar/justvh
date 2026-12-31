package de.tvprobe;


final class AudioSync {
    static final String UNKNOWN="unknown";
    static String source(String code,String original,int channels){
        String name=AudioInfo.codec(code);
        if(name.isEmpty()||name.equals("UND"))name=AudioInfo.codec(original);
        if(name.isEmpty()||channels<=0||channels>32)return UNKNOWN;
        String token=name.startsWith("AC-3 ")? "ac3":name.startsWith("E-AC-3 ")? "eac3":
            name.equals("AAC")?"aac":name.equals("MP2")?"mp2":"other";
        return token+"-"+channels;
    }
    static int limit(int ms){return Math.max(-2000,Math.min(2000,ms));}
    static int step(int ms,int direction){return limit(ms+Integer.signum(direction)*25);}
    static int trim(int mode,String input,int stereo,int surround){
        if(mode!=2)return 0;
        if("ac3-2".equals(input))return limit(stereo);
        if("ac3-6".equals(input))return limit(surround);
        return 0;
    }
    static int total(int base,int extra){return limit(limit(base)+limit(extra));}
    static int compare(int ms){return ms==500?-500:500;}
    static long micros(int ms){return limit(ms)*1000L;}
}
