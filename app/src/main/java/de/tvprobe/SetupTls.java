package de.tvprobe;

import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.net.ssl.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

/** Short-lived server identity. Private key and certificate exist only in RAM. */
final class SetupTls {
    final SSLContext context;
    final String fingerprint;

    SetupTls(InetAddress host) throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair=generator.generateKeyPair();
        byte[] algorithm=seq(der(6,bytes(42,134,72,206,61,4,3,2)));
        byte[] name=seq(der(49,seq(der(6,bytes(85,4,3)),der(12,"JusTVH".getBytes(US_ASCII)))));
        long now=System.currentTimeMillis();
        byte[] extensions=seq(
            seq(der(6,bytes(85,29,17)),der(4,seq(der(135,host.getAddress())))),
            seq(der(6,bytes(85,29,37)),der(4,seq(der(6,bytes(43,6,1,5,5,7,3,1))))));
        byte[] serial=new byte[16];new SecureRandom().nextBytes(serial);serial[0]=1;
        byte[] tbs=seq(der(160,der(2,bytes(2))),der(2,serial),algorithm,name,
            seq(date(now-3600000L),date(now+3600000L)),name,pair.getPublic().getEncoded(),der(163,extensions));
        Signature sig=Signature.getInstance("SHA256withECDSA");
        sig.initSign(pair.getPrivate());sig.update(tbs);
        byte[] encoded=seq(tbs,algorithm,der(3,bytes(0),sig.sign()));
        X509Certificate cert=(X509Certificate)CertificateFactory.getInstance("X.509")
            .generateCertificate(new ByteArrayInputStream(encoded));
        cert.verify(pair.getPublic());
        StringBuilder id=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(encoded))
            id.append(String.format(Locale.ROOT,"%02X",b&255));
        fingerprint=id.toString();
        KeyStore keys=KeyStore.getInstance(KeyStore.getDefaultType());
        keys.load(null,null);
        char[] pass=new char[0];
        keys.setKeyEntry("tv",pair.getPrivate(),pass,new X509Certificate[]{cert});
        KeyManagerFactory managers=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(keys,pass);
        context=SSLContext.getInstance("TLS");
        context.init(managers.getKeyManagers(),null,null);
    }
    private static byte[] date(long t){
        SimpleDateFormat fmt=new SimpleDateFormat("yyMMddHHmmss'Z'",Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return der(23,fmt.format(new Date(t)).getBytes(US_ASCII));
    }
    private static byte[] bytes(int... numbers){
        byte[] out=new byte[numbers.length];int i=0;
        for(int n:numbers)out[i++]=(byte)n;
        return out;
    }
    private static byte[] seq(byte[]... parts){return der(48,parts);}
    private static byte[] der(int tag,byte[]... parts){
        int size=0;for(byte[] p:parts)size+=p.length;
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(tag);
        if(size>=256){out.write(130);out.write(size>>>8);}
        else if(size>=128)out.write(129);
        out.write(size);
        for(byte[] p:parts)out.write(p,0,p.length);
        return out.toByteArray();
    }
}
