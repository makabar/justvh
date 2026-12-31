package de.tvprobe;

/** Live controls are anchored to the panel, independent of text length. */
final class Overlay {
    final int left, width, top, height, above, below, clockTop, pill, listTop, listHeight;
    private final float scale;
    private int px(float x){return Math.round(scale*x);}

    Overlay(int w,int h,boolean more,boolean stats){
        scale=Math.min(w/1104f,h/621f);
        width=w*86/100;
        left=(w-width)/2;
        height=px(Playback.height(more,stats));
        pill=px(32*.90f*.90f);
        top=more?(h-height)/2:h-height-px(30)-pill-px(9);
        above=top-px(9)-pill;
        below=top+height+px(9);
        clockTop=Math.max(px(33),Math.round(h*.055f));
        listTop=clockTop+pill+px(GAP);
        listHeight=Math.min(px(486),h-listTop-px(GAP)-px(PILL)-px(MARGIN));
    }
    // Spend the gap inside the existing footer. Keep the ten programme rows fixed.
    static final int GUIDE_INFO=112, GUIDE_GAP=8, GUIDE_TITLE=22;
    static float piconWidth(float scale){return 51*scale;}
    static float piconHeight(float scale,float rowHeight){
        return Math.max(1,Math.min(rowHeight-9*scale,36*scale));
    }
    float listPiconHeight(int count){
        int area=listHeight-2*px(LIST_PAD)-px(HEADING)-px(HEADER_GAP);
        return piconHeight(px(100)/100f,area/(float)count);
    }
    static final int PANEL=506, HEADING=32, PILL=26, GAP=9, MARGIN=32, LIST_PAD=8, HEADER_GAP=6;
    static final float TITLE=27f*.85f, META=16f*1.10f;
    static int transparency(int saved,boolean legacySolid){
        if(saved<0)return legacySolid?0:6;
        return Math.min(60,saved);
    }
    static int alpha(int percent,boolean floating){
        // Keep detached legends more translucent without affecting lettering or focus.
        int p=floating ? Math.min(65,percent+Math.min(16,percent*3)) : percent;
        return Math.round(255*(100-p)/100f);
    }
    // Reserve 29% on either side. The plain title gets the remaining 42% and rounding.
    static int sideWidth(int innerWidth,int gap){
        return Math.max(0,Math.round((innerWidth-2*gap)*.29f));
    }
    static float arrowCenter(float width,float height,boolean right){
        return right?width-height/2f:height/2f;
    }
    static float labelCenter(float width,float height,boolean right){
        return (width+(right?-height:height))/2f;
    }
    // All methods run on the UI thread. A cancelled fade must never dismiss a
    // replacement panel, even if its completion and timeout are already queued.
    static final class Fade {
        private Runnable current;
        boolean active(){return current!=null;}
        Runnable cancel(){
            Runnable old=current;
            current=null;
            return old;
        }
        Runnable begin(Runnable close){
            current=new Runnable(){
                @Override public void run(){
                    if(current==this)close.run(); // clear() cancels both delivery paths
                }
            };
            return current;
        }
    }
    static boolean showReplayHint(String page,boolean closing,boolean matches){
        return matches&&!closing&&("info".equals(page)||"detail".equals(page));
    }
    static boolean canStart(String page,boolean available,boolean sameProgram){
        return available && sameProgram && ("info".equals(page)||"detail".equals(page));
    }
    static boolean focusReplay(boolean available,boolean scrollable,int direction){
        return available && direction>0 && !scrollable;
    }
}
