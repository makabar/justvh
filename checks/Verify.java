package de.tvprobe;
import java.util.*;
public class Verify{
 static int n;
 static void expect(Object a,Object b){if(!a.equals(b)) throw new AssertionError(a+" vs "+b);n++;}
 public static void main(String[] args)throws Exception{
    ToneTests.run();
    FeatureTests.run();
    UpdateTests.run();
    StationTests.run();
    LookupTests.run();
    for(String t:new String[]{"1","2","04","101","12.2","12.10","36.1","0.1","12.0"}){
        Numbers a=new Numbers(t);expect(a.display(0,0),t);expect(a.display(1,2),"3");expect(a.display(2,1),"");
        expect(Numbers.fromList("3sat",t+" 3sat"),t);
    }
    for(String t:new String[]{"0","",null,"-1","null","0.0"})expect(new Numbers(t).label(0,6,"3sat"),"3sat");
    expect(Numbers.fromList("3sat","3sat"),"");
    expect(Numbers.fromList("3sat","Das Erste"),"");
    List<String> s=new ArrayList<>(Arrays.asList("12.10","0","12.2","9","70","12","1","12.1"));
    s.sort((a,b)->new Numbers(a).compareTo(new Numbers(b)));
    expect(s.toString(),"[1, 9, 12, 12.1, 12.2, 12.10, 70, 0]");
    String id="a".repeat(32);
    Endpoint p=new Endpoint("https://tvh.test:443/tvh/","9981");
    expect(p.base,"https://tvh.test:443/tvh/");
    expect(Picon.playlist("#EXTINF:-1 tvg-logo=\"http://tvh/imagecache/36?ticket=x\",Test"),"imagecache/36");
    expect(Picon.playlist("#EXTINF:-1 logo='picons/zdf.png',Test"),"picons/zdf.png");
    expect(Picon.playlist("#EXTINF:-1 logo='http://tvh/api/status',Test"),"");
    expect(Picture.options(4).isEmpty(),true);
    expect(Picture.options(0).contains("--avcodec-skip-frame=0"),true);
    expect(Picture.options(1).contains("--vout=android_display,none"),true);
    expect(Picture.options(2).contains("--vout=gles2,none"),true);
    expect(Picture.hardware(2),true);expect(Picture.hardware(3),false);expect(Picture.direct(2),false);
    expect(Picon.path("imagecache/42"),"imagecache/42");
    expect(Picon.path("","http://example.test/tvh/imagecache/42?ticket=abc"),"imagecache/42");
    expect(Picon.path("file:///picons/logo.png","/imagecache/1"),"imagecache/1");
    expect(Picon.path("","/picons/das-erste.png"),"picons/das-erste.png");
    expect(Picon.path("https://example.test/other.png","/api/logout"),"");
    for(int i=0;i<10;i++){expect(Dial.digit(i+7),i);expect(Dial.digit(i+144),i);}
    expect(Dial.digit(23),-1);expect(Dial.normalized("0004"),"4");
    expect(Dial.normalized(new Numbers("012.3").original),"12.3");
    expect(Dial.numbered("3",3).exact,2);
    expect(Dial.numbered("3",2).exact,-1);
    Dial.Match m=new Dial.Match();
    m.offer("1","12",3,true);m.offer("1","1",4,false);m.offer("1","1",5,true);m.offer("1","1",6,false);
    expect(m.exact,5);expect(m.longer,true);
    Nav nav=new Nav();
    for(int i=0;i<3;i++){Nav.Group g=new Nav.Group("g"+i,"g");g.ids.add(2*i);g.ids.add(2*i+1);nav.groups.add(g);}
    nav.open(1);expect(nav.focus,1);nav.browse(2,1);expect(nav.focus,4);expect(nav.active,0);
    nav.move(-1);expect(nav.focus,5);nav.open(1);expect(nav.view,0);expect(nav.focus,1);
    expect(nav.zap(1,1,false),0);expect(nav.zap(0,-1,false),1);expect(nav.zap(1,1,true),2);
    expect(nav.active,1);expect(nav.zap(2,-1,true),1);expect(nav.zap(0,-1,true),5);
    expect(nav.zap(5,1,true),0);expect(nav.active,0);
    for(int size:new int[]{1,9,10,11,12,100,1500})for(int count:new int[]{10,12}){
        int prev=0;
        for(int i=0;i<size;i++){
            int first=Nav.startRow(i,size,count);
            expect(first>=prev&&first<=i&&i<first+count&&first<=Math.max(0,size-count),true);
            prev=first;
        }
        expect(prev,Math.max(0,size-count));
    }
    expect(Nav.progress(10,20,9),0);expect(Nav.progress(10,20,15),500);expect(Nav.progress(10,20,22),1000);
    expect(Nav.canChange("recording",100,1),false);expect(Nav.canChange("scheduled",100,95),false);
    expect(Nav.canChange("scheduled",100,90),true);
    expect(p.recording("#EXTM3U\nhttp://other/dvrfile/"+id+"?ticket=abC1&extra=x",id,false),p.base+"dvrfile/"+id+"?ticket=abC1");
    for(String line:new String[]{"http://x/dvrfile/"+id,"http://x/dvrfile/"+"b".repeat(32)+"?ticket=abc"}){
        try{p.recording(line,id,false);throw new AssertionError();}catch(java.io.IOException ok){n++;}
    }
    expect(p.stream("#EXTM3U\nhttp://other/stream/channelid/123?ticket=ffff&profile=abc","pass",false),p.base+"stream/channelid/123?ticket=ffff&profile=pass");
    expect(p.stream("http://server/stream/channel/"+id,"",true),p.base+"stream/channel/"+id);
    expect(new Endpoint("tv.local","9981").base,"http://tv.local:9981/");
    for(String t:new String[]{"", "ftp://tv", "http://tv:99999","http://user:pw@tv","https://tv/path?q=1","https://tv/a/../b"}){
       try{new Endpoint(t,"9981");throw new AssertionError(t);}catch(IllegalArgumentException ok){n++;}
    }
    System.out.println("OK: "+n+" checks");
 }
}
