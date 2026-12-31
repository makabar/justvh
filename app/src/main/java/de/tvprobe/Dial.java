package de.tvprobe;

final class Dial {
    static int digit(int key){
        if(key>=7&&key<=16)return key-7;
        if(key>=144&&key<=153)return key-144;
        return -1;
    }
    static String normalized(String text){
        int pos=0;
        while(pos+1<text.length()&&text.charAt(pos)=='0'&&text.charAt(pos+1)>='0'&&text.charAt(pos+1)<='9')pos++;
        return text.substring(pos);
    }
    // A consecutive channel number is its one-based position. Only a
    // further digit can turn it into another valid channel number.
    static Match numbered(String target,int count){
        Match result=new Match();
        if(target.isEmpty()||target.charAt(0)=='0')return result;
        long value=0;
        for(int i=0;i<target.length();i++){
            int digit=target.charAt(i)-'0';
            if(digit<0||digit>9)return result;
            value=value*10+digit;
            if(value>count)return result;
        }
        result.exact=(int)value-1;
        result.longer=value*10<=count;
        return result;
    }
    static final class Match {
        int exact=-1;
        boolean longer;
        void offer(String input,String number,int index,boolean sameGroup){
            if(number.isEmpty())return;
            if(number.equals(input)&&(exact<0||sameGroup))exact=index;
            if(number.startsWith(input)&&number.length()>input.length())longer=true;
        }
    }
}
