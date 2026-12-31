package de.tvprobe;

final class GuideBarTests {
    private static int n;
    private static void test(boolean ok){
        if(!ok)throw new AssertionError("guide bar "+n);
        n++;
    }
    private static double linear(int c){
        double v=(c&255)/255.0;
        return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);
    }
    private static double luminance(int c){
        return .2126*linear(c>>>16)+.7152*linear(c>>>8)+.0722*linear(c);
    }
    private static double contrast(int a,int b){
        double x=luminance(a),y=luminance(b);
        return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
    }
    public static void main(String[] args){
        int tool=GuideBar.move(GuideBar.GRID,0,-1);
        test(tool==GuideBar.BOUQUET);
        test(GuideBar.move(tool,-1,0)==tool);
        tool=GuideBar.move(tool,1,0);test(tool==GuideBar.TIME);
        tool=GuideBar.move(tool,1,0);test(tool==GuideBar.SEARCH);
        test(GuideBar.move(tool,1,0)==tool);
        test(GuideBar.move(tool,-1,0)==GuideBar.TIME);
        for(int i=0;i<GuideBar.COUNT;i++){
            test(GuideBar.move(i,0,1)==GuideBar.GRID);
            test(GuideBar.move(i,0,-1)==i);
        }
        int[] hours={2,3,4,6};
        test(hours.length==GuideBar.scaleCount());
        for(int i=0;i<hours.length;i++)test(GuideLogic.hours(GuideBar.scaleKey(i))==hours[i]);
        for(int idle:new int[]{RowTone.BUTTON,RowTone.ALTERNATE,RowTone.PLAIN}){
            test(RowTone.state(false,false,idle)==idle);
            test(RowTone.state(false,true,idle)==RowTone.ACTIVE);
            test(RowTone.state(true,true,idle)==RowTone.FOCUS);
            test(RowTone.state(true,false,idle)==RowTone.FOCUS);
        }
        test(RowTone.RADIUS>=12 && RowTone.RADIUS<RowTone.PANEL_RADIUS);
        for(boolean day:new boolean[]{false,true}){
            double last=day?2:-1;
            test(RowTone.color(day,RowTone.PLAIN)==0);
            for(int state:new int[]{RowTone.BUTTON,RowTone.ALTERNATE,RowTone.ACTIVE,RowTone.FOCUS}){
                int c=RowTone.color(day,state);
                test((c>>>24)==255);
                double l=luminance(c);
                test(day?l<last:l>last);
                for(int fg:new int[]{RowTone.text(day),RowTone.secondary(day),RowTone.accent(day)})
                    test(contrast(c,fg)>=4.5);
                test(contrast(c,RowTone.edge(day))>=3);
                last=l;
            }
        }
        System.out.println("OK: "+n+" guide bar and shade checks");
    }
}
