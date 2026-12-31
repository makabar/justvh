package de.tvprobe;

import java.util.*;

final class StartupTests {
    private static int n;
    private static void test(boolean b){if(!b)throw new AssertionError("Startup case "+(n+1));n++;}
    private static Nav.Group group(String id,Integer... members){
        Nav.Group group=new Nav.Group(id,id);group.ids.addAll(Arrays.asList(members));return group;
    }
    public static void main(String[] args){
        Map<String,Integer> stations=new HashMap<>();
        stations.put("one",2);stations.put("two",0);stations.put("three",1);
        Nav nav=new Nav();
        nav.groups.add(group("all",0,1,2));
        nav.groups.add(group("news",1,2));nav.groups.add(group("sports",0));
        nav.open(0);nav.browse(2,0);
        test(Startup.select(nav,stations,"one",false,"news")==2);
        test(nav.focus==2&&nav.active==1&&nav.view==1);
        nav.browse(2,0);
        test(Startup.select(nav,stations,"one",true,"sports")==2);
        test(nav.focus==2&&nav.list().key.equals("news"));
        test(Startup.select(nav,stations,"deleted",true,"news")==1);
        test(Startup.select(nav,stations,"",false,"")==0);
        test(Startup.select(nav,stations,"one",false,"obsolete")==2);
        test(Startup.select(nav,stations,"two",true,"obsolete")==0);
        test(Startup.externalReturn(true,11,11,false));
        test(!Startup.externalReturn(true,11,12,false));
        test(!Startup.externalReturn(true,11,11,true));
        test(!Startup.externalReturn(true,-1,-1,false));
        test(!Startup.externalReturn(false,11,11,false));
        for(int i:new int[]{408,429,500,502,503,504,599})test(Startup.retryHttp(i));
        for(int i:new int[]{400,401,403,404,410,600})test(!Startup.retryHttp(i));
        for(int i=0;i<50;i++)test(Startup.retrySeconds(i)==(i>=4?16:(1<<i)));
        test(Startup.resumeAfterStop(true,false,false,false,false));
        test(Startup.resumeAfterStop(false,true,true,false,false));
        test(!Startup.resumeAfterStop(false,true,false,false,false));
        test(!Startup.resumeAfterStop(false,true,true,true,false));
        test(!Startup.resumeAfterStop(false,true,true,false,true));
        test(!Startup.resumeAfterStop(false,false,true,false,false));
        test(Startup.requestBoot(false,-1,1000,false));
        test(Startup.requestBoot(false,-1,1000,true));
        test(!Startup.requestBoot(true,-1,1000,true));
        test(!Startup.requestBoot(false,1000,1300,true));
        test(!Startup.requestBoot(false,1000,4000,false));
        test(Startup.requestBoot(false,1000,2550,true));
        test(!Startup.requestBoot(true,1000,2550,true));
        test(Startup.miTv("TV MSSP3",null));
        test(Startup.miTv(null,"machuca"));
        test(!Startup.miTv("SHIELD Android TV","mdarcy"));
        test(!Startup.miTv("Z9X","rtk"));
        test(!Startup.miTv(null,null));
        test(Startup.protectVideo(true,false,false));
        test(!Startup.protectVideo(true,false,true));
        test(!Startup.protectVideo(false,false,false));
        test(!Startup.protectVideo(true,true,false));
        test(Startup.confirmVideo(true,true,false,120,7,7));
        test(!Startup.confirmVideo(true,true,false,120,8,7));
        test(!Startup.confirmVideo(true,true,true,120,7,7));
        test(!Startup.confirmVideo(true,false,false,120,7,7));
        test(!Startup.confirmVideo(false,true,false,120,7,7));
        test(!Startup.confirmVideo(true,true,false,0,7,7));
        System.out.println("OK: "+n+" startup checks");
    }
}
