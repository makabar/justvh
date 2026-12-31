package de.tvprobe;

import java.util.*;

final class Build30Tests {
    private static int n;
    private static void test(boolean b){if(!b)throw new AssertionError("Build 34, case "+(n+1));n++;}
    public static void main(String[] args){
        AudioSet vlc=new AudioSet();
        test(!vlc.multiple());test(!vlc.addVlc(-1));test(!vlc.multiple());
        test(vlc.addVlc(102));test(!vlc.addVlc(102));test(!vlc.multiple());
        test(vlc.addVlc(103));test(vlc.multiple());
        AudioSet single=new AudioSet();test(single.addVlc(0));test(!single.multiple());
        AudioSet exo=new AudioSet();
        AudioSet mixed=new AudioSet();
        test(mixed.registerTrack(52,true,true));test(mixed.registerTrack(53,false,false));
        test(!mixed.registerTrack(52,true,true));test(mixed.multiple());
        test(mixed.total()==2&&mixed.playable()==1);
        test(mixed.registerTrack(-1,false,true));test(mixed.playable()==2);
        test(!exo.addExo(false,100));test(exo.addExo(true,101));test(!exo.addExo(true,101));
        test(!exo.multiple());test(!exo.addExo(false,102));test(!exo.multiple());
        test(exo.addExo(true,102));test(exo.multiple());
        AudioSet anonymous=new AudioSet();
        test(anonymous.addExo(true,-1));test(!anonymous.multiple());
        test(anonymous.addExo(true,-1));test(anonymous.multiple());
        String mono=AudioInfo.describe("deu","audio/raw",2,0,"",Locale.GERMAN);
        String ac3=AudioInfo.describe("ger","a52 ",6,448000,"",Locale.GERMAN);
        test(mono.startsWith("Deutsch · PCM · Stereo"));test(!mono.contains("ID"));
        test(ac3.startsWith("Deutsch · AC-3 (Dolby Digital)"));test(ac3.contains("6 ch"));
        test(ac3.endsWith("448 kbit/s"));
        for(String c:new String[]{"audio/raw","s16l","lpcm","S24BE","fl32"})test(AudioInfo.codec(c).equals("PCM"));
        test(AudioInfo.codec("audio/eac3").startsWith("E-AC-3"));
        test(AudioInfo.codec("audio/ac3").equals(AudioInfo.codec("a52")));
        test(AudioInfo.codec("mpga").equals("MPEG Audio"));test(AudioInfo.codec("mp4a").equals("AAC"));
        test(AudioInfo.exoPid("12/621",true,"video/mp2t")==621);
        test(AudioInfo.exoPid("12/621",true,null)==621);
        for(String value:new String[]{"0/100","65536/101","13/0","13/8191","13/8192","100","33/","-1",null})
            test(AudioInfo.exoPid(value,true,null)==-1);
        test(AudioInfo.exoPid("12/129",false,"video/mp2t")==-1);
        test(AudioInfo.exoPid("12/129",true,"audio/mp4")==-1);
        LeftPress key=new LeftPress();
        key.down(100,5);test(key.handle(699,5,true,true)==LeftPress.MENU);test(!key.pending());
        key.down(100,5);test(key.handle(700,5,false,true)==LeftPress.AUDIO);
        test(key.handle(800,5,false,true)==LeftPress.NONE);test(key.handle(900,5,true,true)==LeftPress.NONE);
        key.down(100,5);test(key.handle(701,5,true,true)==LeftPress.AUDIO);
        key.down(100,5);key.cancel();test(key.handle(500,5,true,true)==LeftPress.NONE);
        key.down(100,5);test(key.handle(800,6,true,true)==LeftPress.NONE);
        key.down(100,5);test(key.handle(300,5,true,false)==LeftPress.NONE);
        double hint=CameraFit.hint(960,720);
        test(hint==4d/3&&hint==CameraFit.hint(480,360));
        test(CameraFit.source(0,hint)==hint);test(CameraFit.source(1,16d/9)==4d/3);
        test(CameraFit.source(2,hint)==16d/9);test(CameraFit.source(0,0)==0);
        for(Object bad:new Object[]{null,true,0,-1,12.5,"960",Double.NaN,100000,Double.POSITIVE_INFINITY}){
            test(CameraFit.hint(bad,720)==0);test(CameraFit.hint(720,bad)==0);
        }
        test(CameraFit.hint(1920,1)==0);test(CameraFit.hint(1,1920)==0);
        test(CameraFit.videoHeight(640,hint)==480);
        test(CameraFit.videoHeight(640,CameraFit.hint(480,360))==480);
        test(CameraFit.videoHeight(640,16d/9)==360);
        test(CameraFit.videoHeight(640,1)==640);
        test(CameraFit.videoHeight(540,9d/16)==960);
        test(CameraFit.fitWidth(640,480,4d/3)==640);
        test(CameraFit.fitWidth(640,480,9d/16)==270);
        test(CameraFit.fromTrack(720,576,16,15,false)==4d/3);
        test(CameraFit.fromTrack(1920,1080,1,1,true)==9d/16);
        test(CameraFit.fromTrack(960,720,0,0,false)==hint);
        test(CameraFit.fromTrack(0,720,1,1,false)==0);
        for(int[] screen:new int[][]{{960,540},{1280,720},{1920,1080},{3840,2160}}){
            double unit=screen[1]/621d;
            for(int percent:new int[]{20,25,30,35,40}){
                int full=screen[0]*percent/100-2*(int)Math.round(16*unit);
                for(int lines=1;lines<=4;lines++){
                    int available=screen[1]-(int)Math.round((48+24+24+18+lines*24+6+24)*unit);
                    for(double r:new double[]{0.125,9d/16,0.75,1,4d/3,16d/9,2,8}){
                        int width=CameraFit.fitWidth(full,available,r);
                        int height=CameraFit.videoHeight(width,r);
                        test(width>0&&width<=full&&height>0&&height<=available);
                        test(Math.abs(height-width/r)<=.500001);
                        test(width==full||CameraFit.videoHeight(full,r)>available);
                        if(r>=4d/3)test(width==full);
                    }
                }
            }
        }
        int i=0;
        for(String l:new String[]{"de","en","es","ru","cs","sk","pl","fr"}){
            test(GuideLogic.uiLocale(++i,Locale.ITALIAN).getLanguage().equals(l));
            test(GuideLogic.uiLocale(0,new Locale(l)).getLanguage().equals(l));
            test(GuideLogic.vlc(l).endsWith(l));
        }
        test(GuideLogic.uiLocale(0,Locale.ITALIAN).getLanguage().equals("en"));
        test(GuideLogic.uiLocale(0,Locale.CANADA_FRENCH).equals(Locale.CANADA_FRENCH));
        test(GuideLogic.language(4,"es").equals("es"));
        test(Playback.retryMs(Playback.Fault.NETWORK,0)==350);test(Playback.retryMs(Playback.http(403,true),0)==-1);
        for(String station:new String[]{"ČT 1 HD","TVP2","Россия 24","Dvojka","France 3","La 2","ARTE France"}){
            InternationalStations.Route route=new InternationalStations.Route(station);
            test(route.international!=null&&route.domestic==null);
        }
        test(new InternationalStations.Route("ZDF Россия").domestic==null);
        test(new InternationalStations.Route("ZDF HD").domestic!=null);
        test(new InternationalStations.Route("Das Erste HD").domestic!=null);
        System.out.println("OK: "+n+" checks for audio, remote, camera, languages and routing");
    }
}
