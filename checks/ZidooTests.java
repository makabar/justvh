package de.tvprobe;

import java.util.*;

final class ZidooTests {
    static int checks;
    static void check(boolean yes){
        if(!yes)throw new AssertionError("Z9X check "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        for(int i=0;i<3;i++){
            check(ZidooRules.playKey(false,i)==i);
            check(ZidooRules.playKey(true,i)==(i==1?2:i));
        }
        check(ZidooRules.isZ9x("Z9X","thor32","thor32"));
        for(String name:new String[]{"Z9X","Zidoo Z9x","ZIDOO_Z9X","zidooz9x"})check(ZidooRules.isZ9x(name,"rtk",""));
        for(String name:new String[]{"Z9X PRO","Z9XPro","Z9X_8K","Z9X8K","Shield Android TV","MiTV","Z10 Pro","Z9XS","Zidoo"})
            check(!ZidooRules.isZ9x(name,"",""));
        check(!ZidooRules.isZ9x("Z9X","Zidoo Z9X PRO",""));
        check(ZidooRules.candidate("OMX.realtek.video.decoder.avc",false));
        check(ZidooRules.candidate("c2.rtk.hevc.decoder",false));
        check(!ZidooRules.candidate("OMX.realtek.video.encoder.avc",true));
        for(String name:new String[]{"OMX.google.h264.decoder","c2.android.avc.decoder","OMX.realtek.decoder.secure","OMX.realtek.sw.decoder"})
            check(!ZidooRules.candidate(name,false));
        Set<String> codecs=new HashSet<>(Arrays.asList("video/avc","video/hevc"));
        for(String codec:new String[]{null,"h264","hevc","H265","avc1","hvc1","unknown"})check(!ZidooRules.preferNative(false,true,codecs,codec));
        check(ZidooRules.preferNative(false,true,codecs,"mpgv"));
        check(ZidooRules.preferNative(false,true,Collections.emptySet(),null));
        check(!ZidooRules.preferNative(false,false,Collections.emptySet(),null));
        check(ZidooRules.preferNative(true,true,codecs,"h264"));
        check(!ZidooRules.preferNative(true,false,codecs,"hevc"));
        String base="http://tv.lan:9981/",channel=base+"stream/channelid/4",ticket="?ticket=ok",dvr=base+"dvrfile/0123456789abcdef0123456789abcdef";
        check(ZidooRules.valid(channel+ticket+"&profile=pass",base,false,false));
        check(ZidooRules.valid(dvr+ticket,base,false,true));
        check(ZidooRules.valid(channel,base,true,false));
        for(String link:new String[]{channel,channel+"?password=p",channel+ticket+"&username=u",channel+ticket+"#bad",channel+ticket+"&ticket=2",channel.replace("tv.lan","elsewhere")+ticket,channel.replace("tv.lan","login@tv.lan")+ticket,dvr+ticket})
            check(!ZidooRules.valid(link,base,false,false));
        check(ZidooRules.sameVideo(dvr+ticket,dvr));
        check(!ZidooRules.sameVideo(dvr+ticket,dvr+"?ticket=different"));
        check(ZidooRules.mark(20000,90000,false)==20000);
        check(ZidooRules.mark(89000,90000,false)==0);
        check(ZidooRules.mark(30000,0,false)==-1);
        check(ZidooRules.mark(30000,0,true)==0);
        System.out.println("OK: "+checks+" Z9X checks");
    }
}
