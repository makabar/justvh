package de.tvprobe;

import java.util.*;

/** Android-independent rules used by the guide, recorder and live navigation. */
final class GuideLogic {
    static int hours(int i){return i==1?2:i==2?4:i==3?6:3;}
    static long prime(long now, TimeZone zone){
        Calendar c=Calendar.getInstance(zone);
        c.setTimeInMillis(now*1000L);
        c.set(Calendar.HOUR_OF_DAY,20); c.set(Calendar.MINUTE,15);
        c.set(Calendar.SECOND,0); c.set(Calendar.MILLISECOND,0);
        if(c.getTimeInMillis()/1000<now)c.add(Calendar.DATE,1);
        return c.getTimeInMillis()/1000;
    }
    static String literal(String text){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);
            if("\\.^$|?*+()[]{}".indexOf(ch)>=0)out.append('\\');
            out.append(ch);
        }
        return out.toString();
    }
    static String exact(String title){return "^"+literal(title)+"$";}
    static void visit(List<String> order,String station){
        order.remove(station);order.add(0,station);
        while(order.size()>10)order.remove(order.size()-1);
    }
    static String previous(List<String> order,String current){
        for(String id:order)if(!id.equals(current))return id;
        return "";
    }
    static long bookmark(long pos,long length,boolean ended,long saved){
        if(ended||(length>0&&pos>=Math.max(1,length-4000)))return 0;
        return pos>0?pos:saved;
    }
    // Timers are foreground-only. Never replay a switch missed while asleep.
    static int due(long start,long now,boolean warned){
        if(now>=start)return now-start<15?2:3;
        return !warned&&start-now<=60?1:0;
    }
    // Existing preference indices are part of the on-device data contract.
    private static final String[] UI={"","de","en","es","ru","cs","sk","pl","fr"};
    private static final String[] REGIONS={"","DE","GB","ES","RU","CZ","SK","PL","FR"};
    static Locale uiLocale(int setting,Locale system){
        if(setting>0&&setting<UI.length)return new Locale(UI[setting],REGIONS[setting]);
        if(setting==0&&system!=null){
            for(int i=1;i<UI.length;i++)if(UI[i].equals(system.getLanguage()))return system;
        }
        return Locale.UK;
    }
    static String language(int setting,String system){
        switch(setting){case 1:return "en";case 2:return "es";case 3:return "ru";case 4:return system;
            case 5:return "cs";case 6:return "sk";case 7:return "pl";case 8:return "fr";default:return "de";}
    }
    static String vlc(String code){
        switch(code){case "de":return "deu,ger,de";case "en":return "eng,en";case "es":return "spa,es";case "ru":return "rus,ru";
            case "cs":return "ces,cze,cs";case "sk":return "slk,slo,sk";
            case "pl":return "pol,pl";case "fr":return "fra,fre,fr";default:return code;}
    }
}
