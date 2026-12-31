package de.tvprobe;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import android.graphics.*;
import org.json.JSONObject;
final class SmartEvents implements AutoCloseable {
    interface Sink {
        void accept(SmartEvents source,Event event);
        default void failed(SmartEvents source){}
    }
    static final class Event {
        String title,message,stream,icon,severity;
        String status="",scope="",kind="",actionTicket="",popupId="",callbackPath="/justvh/action";
        int callbackPort=1880;boolean v2,hasMessage,hasStatus,hasActions,hasConfirm,confirm=false;Boolean audio;
        java.net.InetAddress peer;
        final java.util.ArrayList<SmartAction.Choice> actions=new java.util.ArrayList<>();
        int seconds;double displayRatio;Bitmap image;
    }
    final String token;final Sink sink;volatile boolean closed;volatile ServerSocket listener;volatile Socket client;Thread worker;
    SmartEvents(String token,Sink sink){this.token=token;this.sink=sink;}
    void start(){worker=new Thread(this::run,"JusTVH-events");worker.setDaemon(true);worker.start();}
    public void close(){
        closed=true;
        ServerSocket server=listener;
        Socket connection=client;
        try{if(server!=null)server.close();}catch(IOException ignored){}
        try{if(connection!=null)connection.close();}catch(IOException ignored){}
    }
    void run(){
        try(ServerSocket server=new ServerSocket()){
            listener=server;
            if(closed)return;
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(8765));
            while(!closed){
                Socket accepted=server.accept();
                try(Socket socket=accepted){
                    client=socket;
                    if(closed)return;
                    socket.setSoTimeout(2000);
                    handle(socket);
                }catch(IOException|RuntimeException ignored){}
                finally{client=null;}
            }
        }catch(IOException|SecurityException failure){
            if(!closed)sink.failed(this);
        }finally{listener=null;}
    }
    static String line(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();while(b.size()<2048){int c=in.read();if(c<0)throw new EOFException();if(c==10)return b.toString("US-ASCII").trim();b.write(c);}throw new IOException("Header too long");}
    static void reply(Socket s,int code)throws IOException{s.getOutputStream().write(("HTTP/1.1 "+code+(code==200?" OK":" Error")+"\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));}
    void handle(Socket s)throws IOException{
        if(!SmartAction.peerAllowed(s.getInetAddress()) || token.isEmpty()){reply(s,403);return;}
        // Bound the entire read, including peers sending a byte at a time.
        final long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        InputStream in=new BufferedInputStream(new FilterInputStream(s.getInputStream()){
            @Override public int read(byte[] b,int off,int len)throws IOException{
                long left=deadline-System.nanoTime();
                if(left<=0)throw new SocketTimeoutException();
                s.setSoTimeout((int)Math.min(2000,1+left/1000000));
                return super.read(b,off,len);
            }
        });
        String request=line(in);boolean health=request.equals("GET /health HTTP/1.1");if(!health&&!request.equals("POST /event HTTP/1.1")){reply(s,404);return;}String auth="";int length=-1;for(int i=0;;i++){if(i>=24)throw new IOException();String h=line(in);if(h.isEmpty())break;int colon=h.indexOf(':');if(colon<0)throw new IOException();String k=h.substring(0,colon).trim(),v=h.substring(colon+1).trim();if(k.equalsIgnoreCase("Authorization")){if(!auth.isEmpty())throw new IOException();auth=v;}else if(k.equalsIgnoreCase("Content-Length")){if(length!=-1)throw new IOException();length=Integer.parseInt(v);}else if(k.equalsIgnoreCase("Transfer-Encoding"))throw new IOException();}
        if(!MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8),("Bearer "+token).getBytes(StandardCharsets.UTF_8))){reply(s,403);return;}if(health){reply(s,200);return;}if(length<1||length>524288){reply(s,413);return;}
        byte[] bytes=new byte[length];new DataInputStream(in).readFully(bytes);try{JSONObject json=new JSONObject(new String(bytes,StandardCharsets.UTF_8));Event e=new Event();e.title=limit(json.optString("title","Smart Home"),80);e.message=limit(json.optString("message",""),240);e.seconds=Math.max(2,Math.min(300,json.optInt("seconds",30)));e.icon=limit(json.optString("icon",""),24);e.severity=limit(json.optString("severity","info"),16);e.stream=limit(json.optString("stream",""),2048);
        e.displayRatio=CameraFit.hint(json.opt("width"),json.opt("height"));
        e.peer=s.getInetAddress();e.status=limit(json.optString("status",""),120);
        e.scope=limit(json.optString("scope",""),32);if(!SmartAction.validScope(e.scope))e.scope="";
        e.kind=limit(json.optString("kind",""),24);
        e.v2=json.optInt("api",0)==2;
        if(e.v2){
            e.popupId=json.optString("popupId","");
            if(!SmartAction.validPopupId(e.popupId)||!java.util.Arrays.asList("popup","update","close").contains(e.kind)){reply(s,400);return;}
            e.hasMessage=json.has("message");e.hasStatus=json.has("status");e.hasActions=json.has("actions");
            e.hasConfirm=json.has("confirm");
            if((e.hasConfirm&&!(json.opt("confirm") instanceof Boolean))||
               (e.hasActions&&json.optJSONArray("actions")==null)){reply(s,400);return;}
            e.confirm=json.optBoolean("confirm",false);e.callbackPort=json.optInt("callbackPort",1880);e.callbackPath=json.optString("callbackPath","/justvh/v2/action");
            if(json.opt("audio") instanceof Boolean)e.audio=(Boolean)json.opt("audio");
            if("close".equals(e.kind)){if(!closed)sink.accept(this,e);reply(s,200);return;}
        }
        String ticket=json.optString("actionTicket","");
        org.json.JSONArray actions=json.optJSONArray("actions");
        if(actions!=null&&SmartAction.peerAllowed(e.peer)&&SmartAction.validTicket(ticket)&&(e.v2?SmartAction.validCallback(e.callbackPort,e.callbackPath):!e.scope.isEmpty()&&!"status_update".equals(e.kind))){
            e.actionTicket=ticket;java.util.HashSet<String> ids=new java.util.HashSet<>();
            for(int i=0;i<Math.min(3,actions.length());i++){
                JSONObject a=actions.optJSONObject(i);if(a==null)continue;
                String id=a.optString("id",""),label=limit(a.optString("label",""),42).trim();
                if(SmartAction.validId(id)&&!label.isEmpty()&&ids.add(id))e.actions.add(new SmartAction.Choice(id,label));
            }
        }
        String photo=json.optString("image","");if(!photo.isEmpty()){byte[] data=android.util.Base64.decode(photo,android.util.Base64.DEFAULT);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);if(o.outWidth>0&&o.outHeight>0&&o.outWidth<=4096&&o.outHeight<=4096){o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>640)o.inSampleSize*=2;o.inJustDecodeBounds=false;e.image=BitmapFactory.decodeByteArray(data,0,data.length,o);}}if(!closed)sink.accept(this,e);reply(s,200);}catch(Exception ex){reply(s,400);}}
    static String limit(String s,int n){return s.length()>n?s.substring(0,n):s;}
}
