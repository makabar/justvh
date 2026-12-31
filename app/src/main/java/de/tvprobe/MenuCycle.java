package de.tvprobe;

import java.util.function.IntPredicate;

/** Walk a live menu once at most. A menu can lose a replay or audio row while open. */
final class MenuCycle {
    static int next(int count,int current,int direction,IntPredicate available){
        if(count<=0 || (direction!=1 && direction!=-1))return -1;
        int at=current>=0&&current<count?current:(direction>0?count-1:0);
        for(int visited=0;visited<count;visited++){
            at=Math.floorMod(at+direction,count);
            if(available.test(at))return at;
        }
        return -1;
    }
}
