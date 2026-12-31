package de.tvprobe;

/** A negative position keeps navigation inside the programme grid. */
final class GuideBar {
    static final int GRID=-1, BOUQUET=0, TIME=1, SEARCH=2, COUNT=3;
    private static final int[] SCALES={1,0,2,3}; // Keep saved preference IDs from 0.4.2.
    static int move(int from,int dx,int dy){
        if(from==GRID)return dy<0?BOUQUET:GRID;
        if(dy>0)return GRID;
        return Math.max(BOUQUET,Math.min(SEARCH,from+dx));
    }
    static int scaleCount(){return SCALES.length;}
    static int scaleKey(int index){return SCALES[index];}
}
