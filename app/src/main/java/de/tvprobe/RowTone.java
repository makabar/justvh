package de.tvprobe;

/** Dimensions in the 1104 x 621 design space. Only the focus outline moves. */
final class RowTone {
    static final int RADIUS=13, PANEL_RADIUS=20;
    static final int PLAIN=0, BUTTON=1, ALTERNATE=2, ACTIVE=3, FOCUS=4;
    static int state(boolean focus,boolean active,int idle){
        return focus?FOCUS:active?ACTIVE:idle;
    }
    static int text(boolean day){return day?0xff102034:0xfff6faff;}
    static int secondary(boolean day){return day?0xff344961:0xffc7d7e9;}
    static int accent(boolean day){return day?0xff095b96:0xffc0d4e5;}
    static int edge(boolean day){return day?0xff1164aa:0xff9aafc3;}
    static int color(boolean day,int state){
        switch(state){
            case BUTTON:return day?0xffe6eff9:0xff263544;
            case ALTERNATE:return day?0xffdbe8f6:0xff304253;
            case ACTIVE:return day?0xffcfe4f8:0xff374c60;
            case FOCUS:return day?0xffbedfff:0xff405b73;
            default:return 0;
        }
    }
}
