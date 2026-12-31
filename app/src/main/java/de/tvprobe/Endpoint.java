package de.tvprobe;

import java.net.*;
import java.util.*;
import java.util.regex.*;

final class Endpoint {
    final String base,host;
    final int port;
    Endpoint(String input, String separatePort) {
        String s=input.trim();
        if(s.isEmpty()) throw new IllegalArgumentException();
        URI uri=URI.create(s.contains("://")?s:"http://"+s);
        String scheme=uri.getScheme().toLowerCase(Locale.ROOT);
        host=uri.getHost();
        if(!(scheme.equals("http")||scheme.equals("https"))||host==null||uri.getRawUserInfo()!=null||
           uri.getRawQuery()!=null||uri.getRawFragment()!=null)throw new IllegalArgumentException();
        port=uri.getPort()!=-1?uri.getPort():separatePort.trim().isEmpty()?(scheme.equals("https")?443:9981):port(separatePort);
        if(port<1||port>65535)throw new IllegalArgumentException();
        String path=uri.getRawPath().replaceAll("/+$","");
        if(path.contains("..")||!path.matches("[A-Za-z0-9._~/-]*"))throw new IllegalArgumentException();
        base=scheme+"://"+host+":"+port+path+"/";
    }
    static int port(String s){
        int p=Integer.parseInt(s.trim());
        if(p<1||p>65535)throw new IllegalArgumentException();
        return p;
    }
    private static final Pattern IDENTIFIER=Pattern.compile("[A-Fa-f0-9]{32}");
    static boolean validId(String id){return id!=null&&IDENTIFIER.matcher(id).matches();}
    static String id(String id){
        if(!validId(id))throw new IllegalArgumentException();
        return id;
    }
    String direct(String uuid,String profile,boolean file)throws Exception{
        if(file)return base+"dvrfile/"+id(uuid);
        return base+"stream/channel/"+id(uuid)+(profile.isEmpty()?"":"?profile="+
            URLEncoder.encode(profile,"UTF-8").replace("+","%20"));
    }
    String stream(String body,String profile,boolean anonymous) throws Exception {
        for(String row:body.split("\\r?\\n")){
            row=row.trim();
            if(row.isEmpty()||row.startsWith("#"))continue;
            URI u=URI.create(row);
            Matcher m=Pattern.compile("(/?stream/(?:channelid/[0-9]+|channel/[a-fA-F0-9]{32}|channelnumber/[0-9.]+))$").matcher(u.getRawPath());
            if(!m.find())continue;
            String ticket="";
            if(u.getRawQuery()!=null)for(String q:u.getRawQuery().split("&"))
                if(q.matches("ticket=[A-Za-z0-9._~-]+"))ticket=q;
            if(ticket.isEmpty()&&!anonymous)continue;
            String p=profile.isEmpty()?"":(ticket.isEmpty()?"":"&")+"profile="+URLEncoder.encode(profile,"UTF-8").replace("+","%20");
            return base+m.group(1).replaceFirst("^/","")+(ticket.isEmpty()&&p.isEmpty()?"":"?"+ticket+p);
        }
        throw new java.io.IOException("playlist");
    }
    String recording(String body,String uuid,boolean anonymous)throws Exception{
        String path="dvrfile/"+id(uuid);
        for(String line:body.split("\\r?\\n")){
            line=line.trim();if(line.isEmpty()||line.startsWith("#"))continue;
            URI u=URI.create(line);String part=u.getRawPath();
            if(part==null||!(part.endsWith("/"+path)||part.equals(path)))continue;
            if(u.getRawQuery()!=null)for(String q:u.getRawQuery().split("&"))
                if(q.matches("ticket=[A-Za-z0-9._~-]+"))return base+path+"?"+q;
            if(anonymous)return base+path;
        }
        throw new java.io.IOException("No matching recording");
    }
}
