package de.tvprobe;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.*;

public final class SetupTests {
    private static int checks;
    static void ok(boolean v){
        if(!v)throw new AssertionError("Setup check "+(checks+1));
        checks++;
    }
    static String hex(byte[] data){
        StringBuilder out=new StringBuilder();
        for(byte b:data)out.append(String.format(java.util.Locale.ROOT,"%02X",b&255));
        return out.toString();
    }
    static HttpClient client(String expected)throws Exception{
        SSLContext ssl=SSLContext.getInstance("TLS");
        ssl.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] certs,String auth)throws CertificateException{
                throw new CertificateException();
            }
            public void checkServerTrusted(X509Certificate[] certs,String auth)throws CertificateException{
                try{
                    certs[0].checkValidity();
                    if(!expected.equals(hex(MessageDigest.getInstance("SHA-256").digest(certs[0].getEncoded()))))
                        throw new CertificateException();
                }catch(Exception e){throw new CertificateException(e);}
            }
        }},null);
        return HttpClient.newBuilder().sslContext(ssl).version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();
    }
    static HttpResponse<String> send(HttpClient client,String url,String path,String origin,String id,String key,String body)throws Exception{
        HttpRequest req=HttpRequest.newBuilder(URI.create(url+path)).timeout(Duration.ofSeconds(5))
            .header("Origin",origin).header("X-Client",id).header("Authorization","Bearer "+key)
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(req,HttpResponse.BodyHandlers.ofString());
    }
    public static void main(String[] args)throws Exception{
        String longest="https://192.168.200.200:65535/#"+SetupSession.random();
        ok(longest.length()==53);
        ok(TokenQr.encode(longest).length==29);
        ok(TokenQr.encode("a1234567_token").length==29);
        try{TokenQr.encode(longest+"0");throw new AssertionError();}catch(IllegalArgumentException expected){ok(true);}
        AtomicInteger submits=new AtomicInteger();
        try(SetupSession session=new SetupSession(InetAddress.getByName("127.0.0.1"),
                "JusTVH".getBytes(StandardCharsets.UTF_8),"{\"v\":1}",input->{
                    if(!input.equals("prüfen"))throw new IllegalArgumentException();
                    submits.incrementAndGet();return "review";
                })){
            session.start();
            String host=session.origin,token=session.url.split("#")[1],id="a".repeat(32);
            HttpClient browser=client(session.fingerprint);
            ok(session.live());
            ok(send(browser,host,"/read",host,id,"wrong","").statusCode()==403);
            ok(send(browser,host,"/read","https://invalid.test",id,token,"").statusCode()==403);
            ok(send(browser,host,"/apply",host,id,token,"prüfen").statusCode()==403);
            HttpResponse<String> first=send(browser,host,"/read",host,id,token,"");
            ok(first.statusCode()==200&&first.body().equals("{\"v\":1}"));
            ok(first.headers().firstValue("Cache-Control").orElse("").equals("no-store"));
            ok(send(browser,host,"/read",host,"b".repeat(32),token,"").statusCode()==403);
            ok(send(browser,host,"/apply",host,id,token,"x").body().equals("invalid"));
            ok(send(browser,host,"/status",host,id,token,"").body().equals("ready"));
            ok(send(browser,host,"/apply",host,id,token,"prüfen").body().equals("review"));
            ok(send(browser,host,"/apply",host,id,token,"prüfen").body().equals("busy"));
            ok(submits.get()==1);
            ok(first.headers().firstValue("Content-Security-Policy").orElse("").contains("frame-ancestors 'none'"));
            ok(first.headers().firstValue("X-Content-Type-Options").orElse("").equals("nosniff"));
            session.close();ok(!session.live());
        }
        System.out.println("OK: "+checks+" QR and HTTPS session checks");
    }
}
