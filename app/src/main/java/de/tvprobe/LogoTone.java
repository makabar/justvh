package de.tvprobe;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** One content analysis covers the surface, playing row and focus in either theme. */
final class LogoTone {
    static final int AUTO=0, CLEAR=1, LIGHT=2, DARK=3;
    static final int NIGHT=0, DAY=1, PLAYING_NIGHT=2, PLAYING_DAY=3, FOCUS_NIGHT=4, FOCUS_DAY=5;
    static final int LIGHT_COLOR=0xfff6f6f7, DARK_COLOR=0xff171719;
    // Approximate both ends of each gray gradient, including some video bleed-through.
    private static final int[] SURFACES={0xff48484a,0xffc7c7c9,0xff707072,0xffa4a4a6,
        0xffe6e6e9,0xff3e3e40,LIGHT_COLOR,DARK_COLOR,
        0xff171719,0xfffbfbfc,0xff373739,0xffd9d9db,0xffffffff,0xff1a1a1c};
    private static final double[] LINEAR=new double[256];
    static {
        for(int i=0;i<256;i++){
            double v=i/255.0;
            LINEAR[i]=v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);
        }
    }
    static int surface(boolean day,boolean playing,boolean focus){
        return (focus?FOCUS_NIGHT:playing?PLAYING_NIGHT:NIGHT)+(day?1:0);
    }
    static String key(byte[] data,int w,int h){
        try {
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder k=new StringBuilder("v1.").append(w).append('x').append(h).append('.');
            for(byte b:hash)k.append(Character.forDigit((b&255)>>4,16)).append(Character.forDigit(b&15,16));
            return k.toString();
        } catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static double luminance(int c){
        return .2126*LINEAR[(c>>>16)&255]+.7152*LINEAR[(c>>>8)&255]+.0722*LINEAR[c&255];
    }
    private static int mix(int fg,int bg,int alpha){
        return ((fg&255)*alpha+(bg&255)*(255-alpha)+127)/255;
    }
    private static double visible(int fg,int bg,int alpha){
        return .2126*LINEAR[mix(fg>>>16,bg>>>16,alpha)]
            +.7152*LINEAR[mix(fg>>>8,bg>>>8,alpha)]+.0722*LINEAR[mix(fg,bg,alpha)];
    }
    static int background(long result,int surface,int override){
        return override==AUTO?(int)((result>>>(surface*2))&3):override;
    }
    // Exclusive upper bounds, limited to 10 bits by the decoder.
    static int bound(long result,int i){return (int)((result>>>(12+10*i))&1023);}
    static long analyze(int[] argb,int w,int h){
        if(w<=0||h<=0||w>1023||h>1023||argb.length<w*h)throw new IllegalArgumentException();
        int left=w,top=h,right=0,bottom=0,opaque=0;
        double weight=0;
        double[] scores=new double[8],base=new double[SURFACES.length],contrast=new double[SURFACES.length];
        for(int i=0;i<base.length;i++)base[i]=luminance(SURFACES[i]);
        for(int y=0,k=0;y<h;y++)for(int x=0;x<w;x++,k++){
            int c=argb[k],a=c>>>24;
            if(a<24)continue;
            left=Math.min(x,left);right=Math.max(x+1,right);
            top=Math.min(y,top);bottom=Math.max(y+1,bottom);
            if(a>=246)opaque++;
            // Silhouettes and small lettering matter more than large filled interiors.
            boolean edge=x==0||y==0||x+1==w||y+1==h||(argb[k-1]>>>24)<64||
                (argb[k+1]>>>24)<64||(argb[k-w]>>>24)<64||(argb[k+w]>>>24)<64;
            double wt=a*a*(edge?2.25:1.0),luma=luminance(c);
            weight+=wt;
            for(int i=0;i<base.length;i++){
                double fg=a==255?luma:visible(c,SURFACES[i],a),bg=base[i];
                double ratio=(Math.max(fg,bg)+.05)/(Math.min(fg,bg)+.05);
                contrast[i]=Math.min(1,(ratio-1)/2.5);
            }
            for(int i=0;i<6;i++)scores[i]+=wt*Math.min(contrast[i],contrast[i+8]);
            scores[6]+=wt*contrast[6];scores[7]+=wt*contrast[7];
        }
        if(weight==0)return 0;
        boolean selfBacked=opaque>=.985*w*h;
        left=Math.max(0,left-1);top=Math.max(0,top-1);
        right=Math.min(w,right+1);bottom=Math.min(h,bottom+1);
        long bits=((long)left<<12)|((long)top<<22)|((long)right<<32)|((long)bottom<<42);
        for(int i=0;i<6;i++){
            boolean white=scores[6]>scores[7];
            double best=Math.max(scores[6],scores[7]);
            // Prefer a bare logo if backing would add little contrast.
            int tone=selfBacked||scores[i]>=weight*.83||best-scores[i]<weight*.12?CLEAR:white?LIGHT:DARK;
            bits|=(long)tone<<(2*i);
        }
        return bits;
    }
}
