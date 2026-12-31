package de.tvprobe;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** A capability is usable only with the authenticated sender on the trusted LAN.
 * No URL or port is accepted from a popup; no redirects, retries or arbitrary paths. */
final class SmartAction {
    static boolean cachedGate(String raw){
        return "Tor: offen (letzter Wert)".equals(raw)||"Tor: geschlossen (letzter Wert)".equals(raw);
    }
    static String displayStatus(String raw){
        if(raw==null)return "";
        if(cachedGate(raw))return raw.substring(0,raw.indexOf(" ("));
        if(raw.equals("Tor: offen (ermittelt)")||raw.equals("Tor: geschlossen (ermittelt)"))return raw.substring(0,raw.indexOf(" ("));
        if(raw.equals("Tor: offen (ermittelt, gesperrt)")||raw.equals("Tor: geschlossen (ermittelt, gesperrt)"))return raw.replace(" (ermittelt, gesperrt)"," (gesperrt)");
        return raw;
    }
    static final class Permit {
        private final long until;
        private volatile boolean cancelled;
        Permit(long until){this.until=until;}
        boolean valid(long now){return !cancelled&&now<until;}
        void cancel(){cancelled=true;}
    }
    static final class Choice {
        final String id,label;
        Choice(String id,String label){this.id=id;this.label=label;}
    }
    static boolean peerAllowed(InetAddress peer){return peer instanceof Inet4Address&&peer.isSiteLocalAddress();}
    static boolean validId(String id){return id!=null&&id.matches("[a-z][a-z0-9_]{0,31}");}
    static boolean validTicket(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static boolean validScope(String scope){return validId(scope);}
    static boolean validPopupId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{1,64}");}
    static boolean validCallback(int port,String path){return port>=1&&port<=65535&&path!=null&&path.length()<=128&&path.matches("(?:/[A-Za-z0-9_-]+)*/justvh/v2/action");}
    static boolean matchPopup(String activeId,InetAddress activePeer,String incomingId,InetAddress incomingPeer){return validPopupId(activeId)&&activeId.equals(incomingId)&&activePeer!=null&&activePeer.equals(incomingPeer);}

    // Wire v2 updates may omit confirm. Keep the current setting in that case.
    static boolean confirmation(boolean previous,boolean supplied,boolean requested){
        return supplied?requested:previous;
    }
    static boolean usable(InetAddress peer,String ticket,String id){return peerAllowed(peer)&&validTicket(ticket)&&validId(id);}
    static URL destination(InetAddress peer)throws MalformedURLException{
        if(!peerAllowed(peer))throw new MalformedURLException("LAN only");
        return new URL("http",peer.getHostAddress(),1880,"/justvh/action");
    }
    static URL destination(InetAddress peer,int port,String path)throws MalformedURLException{
        if(!peerAllowed(peer)||!validCallback(port,path))throw new MalformedURLException("Invalid LAN callback");
        return new URL("http",peer.getHostAddress(),port,path);
    }
    static int send(InetAddress peer,String ticket,String id){return send(peer,ticket,id,"",1880,"/justvh/action");}
    static int send(InetAddress peer,String ticket,String id,String popupId,int port,String path){
        return send(peer,ticket,id,popupId,port,path,"");
    }
    static boolean validAuthHost(String host){
        if(host==null||!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;
        try{InetAddress a=InetAddress.getByName(host);return peerAllowed(a)&&a.getHostAddress().equals(host);}catch(Exception e){return false;}
    }
    // A caller-supplied path or port must never receive stored credentials.
    static boolean fixedBasicTarget(boolean v2,int port,String path){
        return port==1880 && (v2?"/justvh/v2/action":"/justvh/action").equals(path);
    }
    static String basicFor(InetAddress peer,String host,String user,String pass){
        if(!peerAllowed(peer)||!validAuthHost(host)||!peer.getHostAddress().equals(host)||user.isEmpty()||user.contains(":")||pass.isEmpty())return "";
        return "Basic "+java.util.Base64.getEncoder().encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8));
    }
    static int send(InetAddress peer,String ticket,String id,String popupId,int port,String path,String basic){
        return send(peer,ticket,id,popupId,port,path,basic,()->true);
    }
    static int send(InetAddress peer,String ticket,String id,String popupId,int port,String path,String basic,
                    java.util.function.BooleanSupplier valid){
        if(!valid.getAsBoolean())return 0;
        boolean v2=!popupId.isEmpty();
        if(!usable(peer,ticket,id)||(v2&&(!validPopupId(popupId)||!validCallback(port,path))))return 400;
        HttpURLConnection conn=null;
        try{
            byte[] body=(v2?"{\"action\":\""+id+"\",\"popupId\":\""+popupId+"\"}":"{\"action\":\""+id+"\"}").getBytes(StandardCharsets.UTF_8);
            conn=(HttpURLConnection)(v2?destination(peer,port,path):destination(peer)).openConnection(Proxy.NO_PROXY);
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(2000);conn.setReadTimeout(2500);
            conn.setUseCaches(false);conn.setRequestMethod("POST");conn.setDoOutput(true);
            if(!basic.isEmpty()){
                if(!fixedBasicTarget(v2,port,path))return 400;
                conn.setRequestProperty("Authorization",basic);
                conn.setRequestProperty("X-JusTVH-Action-Ticket",ticket);
            }else conn.setRequestProperty("Authorization","Bearer "+ticket);
            conn.setRequestProperty("Content-Type","application/json");
            conn.setRequestProperty("Connection","close");conn.setFixedLengthStreamingMode(body.length);
            if(!valid.getAsBoolean())return 0;
            try(OutputStream out=conn.getOutputStream()){
                if(!valid.getAsBoolean())return 0;
                out.write(body);
            }
            return conn.getResponseCode();
        }catch(IOException|RuntimeException ex){return 0;}
        finally{if(conn!=null)conn.disconnect();}
    }
}
