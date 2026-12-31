package de.tvprobe;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import static java.nio.charset.StandardCharsets.*;

/** One QR screen, one random port, one browser. No configuration in the URL or HTML. */
final class SetupSession implements AutoCloseable {
    interface Handler {String apply(String data) throws Exception;}
    final String origin,url,fingerprint;
    private final String ticket;
    private String browser;
    private final SSLServerSocket listener;
    private final ThreadPoolExecutor workers=new ThreadPoolExecutor(0,4,10,TimeUnit.SECONDS,new SynchronousQueue<>());
    private final ScheduledThreadPoolExecutor deadlines=new ScheduledThreadPoolExecutor(1);
    private final Set<Socket> clients=ConcurrentHashMap.newKeySet();
    private final long expires=System.nanoTime()+TimeUnit.MINUTES.toNanos(10);
    volatile boolean closed;
    volatile String status="ready";
    private final Handler handler;
    private final byte[] html,model;
    SetupSession(InetAddress host,byte[] html,String model,Handler handler)throws Exception{
        deadlines.setRemoveOnCancelPolicy(true);
        this.handler=handler;this.html=html;this.model=model.getBytes(UTF_8);
        SetupTls tls=new SetupTls(host);
        fingerprint=tls.fingerprint;
        listener=(SSLServerSocket)tls.context.getServerSocketFactory().createServerSocket(0,4,host);
        listener.setEnabledProtocols(Arrays.asList(listener.getSupportedProtocols()).contains("TLSv1.3")?
            new String[]{"TLSv1.3","TLSv1.2"}:new String[]{"TLSv1.2"});
        listener.setSoTimeout(1000);
        origin="https://"+host.getHostAddress()+":"+listener.getLocalPort();
        ticket=random();
        url=origin+"/#"+ticket;
    }
    static String random(){
        byte[] key=new byte[16];new SecureRandom().nextBytes(key);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key);
    }
    void start(){
        new Thread(()->{
            try{
                while(live()){
                    Socket s;
                    try{s=listener.accept();}catch(SocketTimeoutException timeout){continue;}
                    clients.add(s);
                    try{
                        if(!live())throw new RejectedExecutionException();
                        workers.execute(()->{
                            try(Socket socket=s){serve(socket);}
                            catch(Exception ignored){}finally{clients.remove(s);}
                        });
                    }catch(RejectedExecutionException full){clients.remove(s);s.close();}
                }
            }catch(IOException ignored){}finally{close();}
        },"JusTVH-setup").start();
    }
    boolean live(){return !closed&&System.nanoTime()-expires<0;}
    void stopAsync(){
        closed=true;
        new Thread(this::close,"JusTVH-setup-close").start();
    }
    @Override public void close(){
        closed=true;
        try{listener.close();}catch(IOException ignored){}
        for(Socket client:clients)try{client.close();}catch(IOException ignored){}
        deadlines.shutdownNow();workers.shutdownNow();
    }
    private static boolean same(String a,String b){
        return a!=null&&b!=null&&MessageDigest.isEqual(a.getBytes(UTF_8),b.getBytes(UTF_8));
    }
    private synchronized boolean authorize(String path,String bearer,String client){
        if(!live()||!same("Bearer "+ticket,bearer)||client==null||!client.matches("[a-f0-9]{32}"))return false;
        if(browser==null&&path.equals("/read"))browser=client;
        return same(browser,client);
    }
    private synchronized String submit(String data)throws Exception{
        if(!live()||!status.equals("ready"))return "busy";
        status="review";
        try{return handler.apply(data);}
        catch(Exception e){status="ready";throw e;}
    }
    private void serve(Socket s)throws Exception{
        // An inactivity timeout alone can leave a worker occupied for the
        // entire QR session. A separate deadline also covers the TLS handshake.
        s.setSoTimeout(6000);
        ScheduledFuture<?> deadline=deadlines.schedule(()->{
            try{s.close();}catch(IOException ignored){}
        },15,TimeUnit.SECONDS);
        try{readRequest(s);}finally{deadline.cancel(false);}
    }
    private void readRequest(Socket s)throws Exception{
        InputStream in=new BufferedInputStream(s.getInputStream());
        ByteArrayOutputStream header=new ByteArrayOutputStream();
        int tail=0;
        do{
            int b=in.read();if(b<0||header.size()>=8192)return;
            tail=(tail<<8)|b;header.write(b);
        }while(tail!=0x0d0a0d0a);
        String[] lines=header.toString("US-ASCII").split("\\r\\n");
        String[] first=lines[0].split(" ");
        if(first.length!=3||!first[2].equals("HTTP/1.1"))return;
        String path=first[1];
        Map<String,String> headers=new HashMap<>();
        for(int i=1;i<lines.length;i++){
            int sep=lines[i].indexOf(':');if(sep<=0)return;
            if(headers.put(lines[i].substring(0,sep).toLowerCase(Locale.ROOT),lines[i].substring(sep+1).trim())!=null)return;
        }
        if(!live()||!origin.equals("https://"+headers.get("host"))||headers.containsKey("transfer-encoding"))return;
        if(first[0].equals("GET")&&path.equals("/")){reply(s,"200 OK","text/html",html);return;}
        if(!first[0].equals("POST")||!origin.equals(headers.get("origin"))||
            !authorize(path,headers.get("authorization"),headers.get("x-client"))){
            reply(s,"403 Forbidden","text/plain",new byte[0]);return;
        }
        String length=headers.getOrDefault("content-length","0");
        if(!length.matches("[0-9]{1,5}"))return;
        int size=Integer.parseInt(length);
        if(size<0||size>32768)return;
        if(path.equals("/read")){reply(s,"200 OK","application/json",model);return;}
        if(path.equals("/status")){reply(s,"200 OK","text/plain",status.getBytes(UTF_8));return;}
        if(!path.equals("/apply")||size==0)return;
        byte[] bytes=new byte[size];new DataInputStream(in).readFully(bytes);
        String result;
        try{result=submit(new String(bytes,UTF_8));}
        catch(Exception invalid){result="invalid";}
        reply(s,"200 OK","text/plain",result.getBytes(UTF_8));
    }
    private static void reply(Socket s,String result,String type,byte[] data)throws IOException{
        String head="HTTP/1.1 "+result+"\r\nConnection: close\r\nCache-Control: no-store\r\n"+
            "Content-Type: "+type+"; charset=utf-8\r\nReferrer-Policy: same-origin\r\nX-Content-Type-Options: nosniff\r\n"+
            "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'\r\n"+
            "Content-Length: "+data.length+"\r\n\r\n";
        OutputStream out=s.getOutputStream();out.write(head.getBytes(US_ASCII));out.write(data);out.flush();
    }
}
