package de.tvprobe;

/** Width follows the popup preference. Stream pixels contribute a ratio only. */
final class CameraFit {
    private CameraFit(){}
    private static int dimension(Object value){
        if(!(value instanceof Number))return 0;
        double x=((Number)value).doubleValue();
        return x>=1&&x<=32768&&x==Math.rint(x)?(int)x:0;
    }
    static double hint(Object width,Object height){
        int w=dimension(width),h=dimension(height);
        if(w==0||h==0)return 0;
        double ratio=(double)w/h;
        return valid(ratio)?ratio:0;
    }
    static boolean valid(double ratio){return ratio>=0.125&&ratio<=8;}
    static double source(int setting,double hint){
        return setting==1?4d/3:setting==2?16d/9:valid(hint)?hint:0;
    }
    static double fromTrack(int width,int height,int sarNum,int sarDen,boolean rotated){
        if(width<=0||height<=0)return 0;
        double ratio=width/(double)height;
        if(sarNum>0&&sarDen>0)ratio*=sarNum/(double)sarDen;
        if(rotated)ratio=1/ratio;
        return valid(ratio)?ratio:0;
    }
    static int videoHeight(int innerWidth,double ratio){
        if(innerWidth<=0||!valid(ratio))throw new IllegalArgumentException();
        return Math.max(1,(int)Math.round(innerWidth/ratio));
    }
    static int fitWidth(int innerWidth,int availableHeight,double ratio){
        if(videoHeight(innerWidth,ratio)<=availableHeight)return innerWidth;
        // Only a screen-height limit can reduce the preferred width.
        return Math.max(1,Math.min(innerWidth,(int)Math.floor(Math.max(0,availableHeight)*ratio)));
    }
}
