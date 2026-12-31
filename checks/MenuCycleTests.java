package de.tvprobe;

import java.util.ArrayList;

/** Compare navigation with every ordered subset of up to nine visible choices. */
final class MenuCycleTests {
    private static int checks;
    private static void equal(int got,int wanted){
        checks++;
        if(got!=wanted)throw new AssertionError("menu "+checks+": "+got+" != "+wanted);
    }
    public static void main(String[] args){
        for(int n=0;n<=9;n++)for(int visible=0;visible<(1<<n);visible++){
            final int mask=visible;
            ArrayList<Integer> items=new ArrayList<>();
            for(int i=0;i<n;i++)if((mask&(1<<i))!=0)items.add(i);
            for(int d:new int[]{-1,1}){
                int first=items.isEmpty()?-1:items.get(d>0?0:items.size()-1);
                equal(MenuCycle.next(n,-1,d,i->(mask&(1<<i))!=0),first);
                for(int k=0;k<items.size();k++){
                    int next=items.get(Math.floorMod(k+d,items.size()));
                    equal(MenuCycle.next(n,items.get(k),d,i->(mask&(1<<i))!=0),next);
                }
            }
        }
        // Current row disappears, headers are skipped, horizontal keys cannot move focus.
        equal(MenuCycle.next(8,3,1,i->i==2||i==6),6);
        equal(MenuCycle.next(8,3,-1,i->i==2||i==6),2);
        equal(MenuCycle.next(8,2,0,i->true),-1);
        System.out.println("OK: "+checks+" vertical menu navigation checks");
    }
}
