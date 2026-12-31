package de.tvprobe;

import java.util.Locale;
import java.util.ArrayList;

/** Describe the compressed or raw INPUT, never the configured output device. */
final class AudioInfo {
    private AudioInfo(){}
    static String codec(String value){
        if(value==null)return "";
        String c=value.trim().toLowerCase(Locale.ROOT);
        if(c.startsWith("audio/"))c=c.substring(6);
        switch(c){
            case "a52":case "ac3":case "ac-3":case "a52b":return "AC-3 (Dolby Digital)";
            case "eac3":case "ec-3":case "e-ac-3":case "eac-3":return "E-AC-3 (Dolby Digital Plus)";
            case "eac3-joc":return "E-AC-3 JOC (Dolby Atmos)";
            case "truehd":case "trhd":case "mlp":return "Dolby TrueHD";
            case "mp4a-latm":case "mp4a":case "aac":case "adts":return "AAC";
            case "mpeg-l2":case "mp2":case "mp2a":return "MP2";
            case "mpeg-l1":return "MP1";
            case "mpeg":case "mpga":return "MPEG Audio";
            case "vnd.dts":case "dts":return "DTS";
            case "vnd.dts.hd":case "dtsh":return "DTS-HD";
            case "raw":case "pcm":case "lpcm":case "sowt":case "twos":case "araw":
            case "fl32":case "fl64":case "f32l":case "f64l":return "PCM";
            case "unknown":case "und":case "x-unknown":return "";
            default:
                if(c.matches("[su](8|16|24|32)(l|b|le|be)?"))return "PCM";
                return c.matches("[a-z0-9._+-]{1,28}")?c.toUpperCase(Locale.ROOT):"";
        }
    }
    static String language(String code,Locale locale){
        if(code==null||code.isEmpty()||code.equals("und"))return "";
        String l=code.toLowerCase(Locale.ROOT);
        switch(l){
            case "deu":case "ger":l="de";break;
            case "eng":l="en";break;
            case "spa":l="es";break;
            case "rus":l="ru";break;
            case "ces":case "cze":l="cs";break;
            case "slk":case "slo":l="sk";break;
            case "pol":l="pl";break;
            case "fra":case "fre":l="fr";break;
        }
        return Locale.forLanguageTag(l).getDisplayLanguage(locale);
    }
    static String describe(String code,String codec,int channels,int bitrate,String extra,Locale locale){
        ArrayList<String> fields=new ArrayList<>();
        String lang=language(code,locale), encoding=codec(codec);
        if(!lang.isEmpty())fields.add(lang);
        if(extra!=null&&!extra.isEmpty())fields.add(extra);
        if(!encoding.isEmpty())fields.add(encoding);
        if(channels>0&&channels<=64)fields.add(channels==1?"Mono":channels==2?"Stereo":channels+" ch");
        if(bitrate>=1000)fields.add(Math.round(bitrate/1000f)+" kbit/s");
        return String.join(" · ",fields);
    }
    // In a progressive TS, Media3's TsExtractor assigns programNumber/elementaryPid.
    // HLS uses stream types instead, so never interpret its IDs as PIDs.
    static int exoPid(String id,boolean progressive,String container){
        if(id==null)return -1;
        if(progressive&&(container==null||"video/mp2t".equalsIgnoreCase(container))&&id.matches("[0-9]{1,5}/[0-9]{1,4}")){
            String[] parts=id.split("/");
            int program=Integer.parseInt(parts[0]),pid=Integer.parseInt(parts[1]);
            if(program>0&&program<=65535&&pid>=16&&pid<8191)return pid;
        }
        return -1;
    }
}
