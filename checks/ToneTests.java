package de.tvprobe;

import java.util.Arrays;

final class ToneTests {
    private static void is(long packed,int surface,int expect){
        Verify.expect(LogoTone.background(packed,surface,0),expect);
    }
    static void run(){
        int w=36,h=24;
        int[] pixels=new int[w*h];
        Verify.expect(LogoTone.analyze(pixels,w,h),0L);
        for(int p=0;p<pixels.length;p++)pixels[p]=0x00ffffff;
        Verify.expect(LogoTone.analyze(pixels,w,h),0L);
        // Same logo over differently colored surfaces. Hidden RGB must be ignored.
        for(int color:new int[]{0xffffffff,0xffeeeeee,0xc0ffffff,0xff000000,0xff111113,0xc0000000}){
            boolean white=(color&255)>128;
            Arrays.fill(pixels,white?0:0xffffff);
            for(int y=4;y<20;y++)for(int x=5;x<31;x++)
                if(x<8||x>27||y>16)pixels[y*w+x]=color;
            long pack=LogoTone.analyze(pixels,w,h);
            Verify.expect(LogoTone.bound(pack,0),4);Verify.expect(LogoTone.bound(pack,1),3);
            Verify.expect(LogoTone.bound(pack,2),32);Verify.expect(LogoTone.bound(pack,3),21);
            for(int i=0;i<6;i++)for(int forced=1;forced<=3;forced++)
                Verify.expect(LogoTone.background(pack,i,forced),forced);
            is(pack,LogoTone.NIGHT,white?LogoTone.CLEAR:LogoTone.LIGHT);
            is(pack,LogoTone.DAY,white?LogoTone.DARK:LogoTone.CLEAR);
            is(pack,LogoTone.FOCUS_NIGHT,white?LogoTone.DARK:LogoTone.CLEAR);
            is(pack,LogoTone.FOCUS_DAY,white?LogoTone.CLEAR:LogoTone.LIGHT);
            is(pack,LogoTone.PLAYING_NIGHT,white?LogoTone.CLEAR:LogoTone.LIGHT);
            is(pack,LogoTone.PLAYING_DAY,white?LogoTone.DARK:LogoTone.CLEAR);
        }
        Arrays.fill(pixels,0xff19191b);
        for(int i=100;i<120;i++)pixels[i]=0xffffffff;
        long baked=LogoTone.analyze(pixels,w,h);
        for(int i=0;i<6;i++)is(baked,i,LogoTone.CLEAR);
        // Transparent margins with blue text, then yellow text.
        Arrays.fill(pixels,0);
        Arrays.fill(pixels,105,145,0xff00377c);
        is(LogoTone.analyze(pixels,w,h),LogoTone.NIGHT,LogoTone.LIGHT);
        Arrays.fill(pixels,105,145,0xffffda00);
        is(LogoTone.analyze(pixels,w,h),LogoTone.DAY,LogoTone.DARK);
        Verify.expect(LogoTone.surface(false,true,true),LogoTone.FOCUS_NIGHT);
        Verify.expect(LogoTone.surface(true,true,false),LogoTone.PLAYING_DAY);
        byte[] first={1,2,3},same=first.clone(),other={1,2,4};
        Verify.expect(LogoTone.key(first,w,h),LogoTone.key(same,w,h));
        Verify.expect(LogoTone.key(first,w,h).equals(LogoTone.key(other,w,h)),false);
        Verify.expect(LogoTone.key(first,w,h).equals(LogoTone.key(first,w+1,h)),false);
        for(int width:new int[]{1,2,7,160,249})for(int height:new int[]{1,5,185}){
            int[] p=new int[width*height];p[p.length-1]=0xffffffff;
            long packed=LogoTone.analyze(p,width,height);
            Verify.expect(LogoTone.bound(packed,2),width);Verify.expect(LogoTone.bound(packed,3),height);
        }
    }
}
