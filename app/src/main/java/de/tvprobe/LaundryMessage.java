package de.tvprobe;

/** Text-only appliance events. Line one is the event, details follow in sender order. */
final class LaundryMessage {
    private LaundryMessage(){}
    static final int MAX_LINES=8;
    static boolean applies(String icon,boolean image,String stream,boolean interactive){
        return "laundry".equals(icon)&&!image&&(stream==null||stream.isEmpty())&&!interactive;
    }
    static String lines(String raw){
        if(raw==null||raw.isEmpty())return "";
        StringBuilder text=new StringBuilder(raw.length());
        for(String row:raw.replace('\r','\n').split("\n")){
            String part=row.trim();
            if(part.isEmpty())continue;
            if(text.length()>0)text.append('\n');
            text.append(part);
        }
        return text.toString();
    }
    static int inset(boolean narrow){return narrow?13:18;}
}
