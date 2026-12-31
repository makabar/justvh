package de.tvprobe;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Decode a single EPG/DVR row at a time. Never retain the complete response tree. */
final class ShowFeed {
    static final int MAX_BYTES=16*1024*1024;
    private static final class Limited extends FilterInputStream {
        private int left=MAX_BYTES;
        Limited(InputStream in){super(in);}
        private int count(int n)throws IOException{
            if(n>0&&(left-=n)<0)throw tooLarge();
            return n;
        }
        @Override public int read()throws IOException{
            int b=super.read();if(b!=-1)count(1);return b;
        }
        @Override public int read(byte[] b,int off,int len)throws IOException{
            return count(super.read(b,off,Math.min(len,left+1)));
        }
    }
    static Server.Problem tooLarge(){
        return new Server.Problem(Words.text(R.string.ui_tvheadend_response_too_large_narrow__355));
    }
    private static JSONObject row(JsonReader in,int depth)throws Exception{
        if(depth>8)throw tooLarge();
        JSONObject values=new JSONObject();
        in.beginObject();
        while(in.hasNext()){
            String field=in.nextName();
            switch(in.peek()){
                case BEGIN_OBJECT:values.put(field,row(in,depth+1));break;
                case STRING:values.put(field,in.nextString());break;
                case NUMBER:
                    String n=in.nextString();
                    try{values.put(field,Long.parseLong(n));}
                    catch(NumberFormatException e){values.put(field,n);}
                    break;
                case BOOLEAN:values.put(field,in.nextBoolean());break;
                default:in.skipValue(); // Show has no array fields.
            }
        }
        in.endObject();
        return values;
    }
    private static void rows(JsonReader in,int limit,NetJob job,Consumer<JSONObject> consume)throws Exception{
        in.beginArray();
        int count=0;
        while(in.hasNext()){
            if(job!=null&&(count&31)==0)job.check();
            if(++count>limit)throw tooLarge();
            consume.accept(row(in,0));
        }
        in.endArray();
    }
    static void read(InputStream raw,int limit,NetJob job,Consumer<JSONObject> consume)throws Exception{
        try(JsonReader in=new JsonReader(new InputStreamReader(new Limited(raw),java.nio.charset.StandardCharsets.UTF_8))){
            if(in.peek()==JsonToken.BEGIN_ARRAY)rows(in,limit,job,consume);
            else{
                boolean found=false;
                in.beginObject();
                while(in.hasNext()){
                    if("entries".equals(in.nextName())){
                        if(found)throw new IOException("Duplicate entries");
                        rows(in,limit,job,consume);
                        found=true;
                    }else in.skipValue();
                }
                in.endObject();
                if(!found)throw new IOException("Missing entries");
            }
            if(in.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Unexpected data");
            if(job!=null)job.check();
        }
    }
}
