package de.tvprobe;

import java.io.*;
import java.util.concurrent.TimeUnit;
import java.net.*;
import okhttp3.*;
import java.util.*;

/** Isolate online sources from the TVH client and from one another's redirects. */
final class ReplayNetwork {
    static final String INDEX="https://mediathekviewweb.de/api/query";
    private static final String AGENT="JusTVH/"+BuildConfig.VERSION_NAME;
    private static final OkHttpClient CLIENT=new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(5,TimeUnit.SECONDS).readTimeout(7,TimeUnit.SECONDS)
            .callTimeout(10,TimeUnit.SECONDS).build();
    private final OkHttpClient client;
    private final NetJob job;
    private final long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(38);
    private int remaining=18;
    private final Map<String,Body> playlistCache=new HashMap<>();
    private int cachedBytes;
    String lastError="";
    boolean transientFailure;
    int requests;
    ReplayNetwork(NetJob job){this(job,CLIENT);}
    ReplayNetwork(NetJob job,OkHttpClient client){this.job=job;this.client=client;}
    private static boolean allowed(HttpUrl url){
        return url!=null&&url.username().isEmpty()&&url.password().isEmpty()&&ReplayRules.safe(url.toString());
    }
    static OkHttpClient playback(){
        // Validate every nested playlist, audio resource, subtitle, key and segment too.
        return CLIENT.newBuilder().callTimeout(0,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS)
            .addInterceptor(chain->{
                Request req=chain.request().newBuilder().header("User-Agent",AGENT).build();
                for(int hop=0;hop<5;hop++){
                    if(!allowed(req.url()))throw new IOException("Media host");
                    Response res=chain.proceed(req);
                    if(!res.isRedirect())return res;
                    String location=res.header("Location");
                    res.close();
                    HttpUrl next=location==null?null:req.url().resolve(location);
                    if(!allowed(next))throw new IOException("Media redirect");
                    req=req.newBuilder().url(next).build();
                }
                throw new IOException("Media redirect limit");
            }).build();
    }
    static final class Body {
        final HttpUrl url;
        final String text;
        Body(HttpUrl url,String text){this.url=url;this.text=text;}
    }
    boolean room(){
        try{job.check();}catch(InterruptedIOException stopped){return false;}
        if(remaining<=0||deadline-System.nanoTime()<=0){failure("budget",true);return false;}
        return true;
    }
    boolean reserve(int calls,long ms){
        return room()&&remaining>=calls&&deadline-System.nanoTime()>TimeUnit.MILLISECONDS.toNanos(ms);
    }
    private Body failure(String reason,boolean temporary){
        lastError=reason;transientFailure|=temporary;
        return null;
    }
    String json(String url){
        Body response=read(url,null,false,1024*1024);
        return response==null?"":response.text;
    }
    String query(String body){
        Body response=read(INDEX,body,false,2000000);
        return response==null?"":response.text;
    }
    Body playlist(String url){
        if(!room())return null;
        Body existing=playlistCache.get(url);
        if(existing!=null)return existing;
        Body body=read(url,null,false,2000000);
        if(body!=null&&body.text.startsWith("#EXTM3U")&&cachedBytes+body.text.length()<700000){
            playlistCache.put(url,body);
            cachedBytes+=body.text.length();
        }
        return body;
    }
    String mp4(String url){
        Body response=read(url,null,true,64);
        return response==null?"":response.url.toString();
    }
    private Body read(String url,String query,boolean probe,int cap){
        try{
            if(query!=null?!INDEX.equals(url):!ReplayRules.safe(url))return failure("blocked",false);
            HttpUrl current=HttpUrl.get(url);
            for(int hop=0;hop<5;hop++){
                if(!room())return null;
                if(query==null&&!allowed(current))return failure("blocked",false);
                Request.Builder req=new Request.Builder().url(current).header("User-Agent",AGENT);
                if(query!=null){
                    req.post(RequestBody.create(query,MediaType.get("application/json; charset=utf-8")));
                }
                if(probe)req.header("Range","bytes=0-63");
                Call call=client.newCall(req.build());
                long left=deadline-System.nanoTime();
                if(left<=0)return failure("budget",true);
                call.timeout().timeout(Math.min(TimeUnit.SECONDS.toNanos(10),left),TimeUnit.NANOSECONDS);
                requests++;remaining--;
                try(Response r=job.execute(call)){
                    if(r.isRedirect()&&query==null){
                        String to=r.header("Location");
                        current=to==null?null:current.resolve(to);
                        if(!allowed(current))return failure("redirect",false);
                        continue;
                    }
                    int status=r.code();
                    if(!r.isSuccessful()||r.body()==null)return failure("http"+status,status>=500||status==408||status==429);
                    if(probe){
                        byte[] bytes=r.peekBody(cap).bytes();
                        if(bytes.length<12||bytes[4]!='f'||bytes[5]!='t'||bytes[6]!='y'||bytes[7]!='p')return failure("format",false);
                        return new Body(current,"mp4");
                    }
                    // Check the decoded size, including chunked and gzip responses.
                    // Read the already buffered data instead of cloning the whole body.
                    ResponseBody body=r.body();
                    if(body.contentLength()>cap||body.source().request(cap+1L))return failure("oversize",false);
                    String text=body.string();
                    if(text.startsWith("\ufeff"))text=text.substring(1);
                    return new Body(current,text.trim());
                }
            }
            return failure("redirect",false);
        }catch(UnknownHostException e){return failure("dns",true);}
        catch(javax.net.ssl.SSLException e){return failure("tls",true);}
        catch(InterruptedIOException e){return failure("timeout",true);}
        catch(IOException e){return failure("network",true);}
        catch(IllegalArgumentException e){return failure("invalid",false);}
    }
}
