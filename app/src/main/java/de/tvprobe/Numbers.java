package de.tvprobe;

import java.util.regex.*;

final class Numbers implements Comparable<Numbers> {
    static final Pattern CODE=Pattern.compile("([0-9]{1,10})(?:[.]([0-9]{1,10}))?");
    final long major,minor;
    final String original;
    Numbers(String raw){
        String s=raw==null?"":raw.trim();
        Matcher m=CODE.matcher(s);
        boolean valid=m.matches();
        long a=valid?Long.parseLong(m.group(1)):0;
        long b=valid&&m.group(2)!=null?Long.parseLong(m.group(2)):0;
        original=a==0&&b==0?"":s;
        major=original.isEmpty()?Long.MAX_VALUE:a;
        minor=b;
    }
    static String fromList(String plain,String prefixed){
        if(plain==null||plain.isEmpty()||prefixed==null||!prefixed.endsWith(" "+plain))return "";
        String candidate=prefixed.substring(0,prefixed.length()-plain.length()).trim();
        return new Numbers(candidate).original;
    }
    public int compareTo(Numbers other){
        int n=Long.compare(major,other.major);
        return n!=0?n:Long.compare(minor,other.minor);
    }
    String display(int mode,int position){
        if(mode==2)return "";
        return mode==1?Integer.toString(position+1):original;
    }
    String label(int mode,int position,String name){
        String n=display(mode,position);return n.isEmpty()?name:n+"   "+name;
    }
}
