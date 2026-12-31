package de.tvprobe;

import java.util.*;
import java.util.regex.Pattern;
import java.time.*;

public final class GuideTests {
    private static int n;
    static void expect(boolean b){if(!b)throw new AssertionError("guide "+n);n++;}
    public static void main(String[] args){
        for(int i=0;i<4;i++)expect(GuideLogic.hours(i)==new int[]{3,2,4,6}[i]);
        expect(GuideLogic.hours(-1)==3);
        ZoneId zone=ZoneId.of("Europe/Berlin");
        for(String day:new String[]{"2026-03-28","2026-10-24","2026-12-31","2028-02-28"}){
            ZonedDateTime p=LocalDate.parse(day).atTime(20,15).atZone(zone);
            for(long d:new long[]{-1,0,1,3600})expect(GuideLogic.prime(p.toEpochSecond()+d,TimeZone.getTimeZone(zone))==(d<=0?p:p.plusDays(1)).toEpochSecond());
        }
        List<String> order=new ArrayList<>();
        for(int i=0;i<22;i++)GuideLogic.visit(order,"s"+i);
        expect(order.size()==10&&!order.contains("s11"));
        GuideLogic.visit(order,"s13");
        expect(order.size()==10&&new HashSet<>(order).size()==10);
        expect(GuideLogic.previous(order,"s13").equals("s21"));
        expect(GuideLogic.previous(order,"unconfirmed").equals("s13"));
        expect(GuideLogic.previous(Collections.emptyList(),"a").isEmpty());
        for(String s:new String[]{"Der Bär (2)","C++","[1] $1.00","a+b*c?","A|B","WDR.3","^ABC$","a\\b","{2}","ÄÖÜ & ß"}){
            Pattern r=Pattern.compile(GuideLogic.exact(s));expect(r.matcher(s).matches());expect(!r.matcher(s+" II").matches());
        }
        expect(GuideLogic.due(100,39,false)==0);
        expect(GuideLogic.due(100,40,false)==1);
        expect(GuideLogic.due(100,50,true)==0);
        expect(GuideLogic.due(100,100,true)==2);
        expect(GuideLogic.due(100,115,false)==3);
        expect(GuideLogic.bookmark(55_000,60_000,false,0)==55_000);
        expect(GuideLogic.bookmark(0,0,false,6000)==6000);
        expect(GuideLogic.bookmark(56_000,60_000,false,0)==0);
        expect(GuideLogic.bookmark(55_000,0,true,99)==0);
        for(int i=0;i<5;i++){
            String code=GuideLogic.language(i,"it");
            expect(code.equals(new String[]{"de","en","es","ru","it"}[i]));
            expect(GuideLogic.vlc(code).endsWith(code));
        }
        for(int status:new int[]{401,408,429,503})
            expect(Playback.retryMs(Playback.http(status,false),0)==350);
        System.out.println("OK: "+n+" guide checks");
    }
}
