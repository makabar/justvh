package de.tvprobe;

import java.util.regex.*;

final class Picon {
    static final Pattern CACHE=Pattern.compile("(?:^|/)imagecache/([0-9]+)(?:[?].*)?$");
    static final Pattern FILE=Pattern.compile("(?:^|/)((?:picons?|logos?|icons?)/[A-Za-z0-9_+().~-]+[.](?:png|webp|jpe?g))$",Pattern.CASE_INSENSITIVE);
    static final Pattern ATTRIBUTE=Pattern.compile("(?i)(?:tvg-logo|logo)=[\"']([^\"']+)[\"']");
    static String playlist(String body){
        Matcher m=ATTRIBUTE.matcher(body);
        while(m.find()){
            String value=path(m.group(1));
            if(!value.isEmpty())return value;
        }
        return "";
    }
    static String path(String... refs){
        for(Pattern p:new Pattern[]{CACHE,FILE})for(String ref:refs){
            if(ref==null)continue;
            Matcher m=p.matcher(ref);
            if(m.find())return p==CACHE?"imagecache/"+m.group(1):m.group(1);
        }
        return "";
    }
}
