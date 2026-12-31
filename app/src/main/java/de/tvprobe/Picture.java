package de.tvprobe;

import java.util.ArrayList;
import java.util.Collections;

final class Picture {
    static final String[] MODES={"Automatisch","Android direkt","OpenGL ES · Hardware","OpenGL ES · Software","Wie in 0.1.0"};
    static ArrayList<String> options(int mode){
        ArrayList<String> opts=new ArrayList<>();
        if(mode==4)return opts;
        Collections.addAll(opts,"--avcodec-skiploopfilter=0","--avcodec-skip-frame=0","--avcodec-skip-idct=0");
        if(mode==1)opts.add("--vout=android_display,none");
        if(mode==2||mode==3)opts.add("--vout=gles2,none");
        return opts;
    }
    static final String[] NAMES={"","","auto","yadif2x","yadif","bob","linear","blend"};
    static ArrayList<String> options(int mode,int filter){
        ArrayList<String> a=options(mode);
        if(filter>0&&filter<NAMES.length){
            a.add("--deinterlace="+(filter==1?"0":filter==2?"-1":"1"));
            if(filter>1)a.add("--deinterlace-mode="+NAMES[filter]);
        }
        return a;
    }
    static boolean hardware(int mode){return mode!=3;}
    static boolean direct(int mode){return mode!=2&&mode!=3;}
}
