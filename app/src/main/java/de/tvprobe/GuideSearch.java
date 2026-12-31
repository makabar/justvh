package de.tvprobe;
import org.json.*;
import java.util.*;
import java.net.URLEncoder;

final class GuideSearch {
    final List<Show> hits=new ArrayList<>();
    final int next;
    static final int PAGE=50;
    GuideSearch(Server server,String term,int genre,int offset,NetJob job)throws Exception{
        String path="api/epg/events/grid?sort=start&dir=asc&limit="+PAGE+"&start="+offset;
        if(!term.isEmpty())path+="&fulltext=1&title="+URLEncoder.encode(GuideLogic.literal(term),"UTF-8").replace("+","%20");
        if(genre!=0)path+="&contentType="+genre;
        JSONObject obj=new JSONObject(server.getWith(server.client,path,job));
        JSONArray data=obj.getJSONArray("entries");
        Set<String> seen=new HashSet<>();
        long now=Show.now();
        for(int i=0;i<data.length()&&i<PAGE;i++){
            job.check(); Show s=new Show(data.getJSONObject(i));
            if(s.stop<=now||!server.index.containsKey(s.channel)||!seen.add(s.channel+"/"+s.start))continue;
            hits.add(s);
        }
        int end=offset+Math.min(PAGE,data.length());
        next=end>offset&&end<obj.optInt("totalCount",end)?end:-1;
    }
}
