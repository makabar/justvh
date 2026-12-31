package de.tvprobe;

import java.util.*;
import org.json.*;

/** Build a short list of editions, not a row per codec, subtitle or quality. */
final class MediathekIndex {
    static final class Edition {
        final String identity;
        final LinkedHashSet<String> regular=new LinkedHashSet<>(),accessible=new LinkedHashSet<>();
        final Set<String> arteIds=new LinkedHashSet<>();
        int rank;
        Edition(String identity){this.identity=identity;}
        List<String> links(){
            LinkedHashSet<String> ordered=new LinkedHashSet<>(regular);
            ordered.addAll(accessible);
            return new ArrayList<>(ordered);
        }
    }
    private final Catalogue wanted;
    private final Broadcasters station;
    private final boolean arte;
    private final Map<String,Edition> editions=new LinkedHashMap<>();
    private final Set<String> visited=new HashSet<>();
    private final Map<String,Boolean> acceptedChannels=new HashMap<>();
    int rows,queries;
    boolean unavailable,ambiguous;
    MediathekIndex(Catalogue wanted,Broadcasters station){
        this.wanted=wanted;this.station=station;arte="ARTE".equals(station.station);
    }
    private String body(String channel,String term)throws JSONException{
        JSONArray fields=new JSONArray().put("title").put("topic").put("description");
        JSONArray clauses=new JSONArray()
                .put(new JSONObject().put("fields",new JSONArray().put("channel")).put("query",channel))
                .put(new JSONObject().put("fields",fields).put("query",term));
        return new JSONObject().put("queries",clauses).put("sortBy","timestamp")
                .put("sortOrder","desc").put("future",true).put("offset",0).put("size",80).toString();
    }
    void request(ReplayNetwork net,String channel,String term){
        if(!visited.add(channel+"\n"+term))return;
        queries++;
        acceptedChannels.clear(); // A second catalogue can have a different parent channel.
        try{
            String response=net.query(body(channel,term));
            JSONArray hits=new JSONObject(response).getJSONObject("result").getJSONArray("results");
            for(int i=0;i<Math.min(hits.length(),100);i++){
                JSONObject row=hits.optJSONObject(i);
                if(row!=null)accept(channel,row);
            }
        }catch(JSONException|RuntimeException badResponse){unavailable=true;}
    }
    private void accept(String channel,JSONObject row){
        String stationLabel=row.optString("channel","");
        Boolean accepted=acceptedChannels.get(stationLabel);
        if(accepted==null){
            accepted=station.accepts(channel,stationLabel);
            acceptedChannels.put(stationLabel,accepted);
        }
        if(!accepted)return;
        String name=row.optString("title",""),topic=row.optString("topic","");
        if(name.isEmpty()||name.length()>512||topic.length()>512||!station.correctRegion(name,topic))return;
        rows++;
        long at=row.optLong("timestamp"),length=row.optLong("duration");
        if(at>100000000000L)at/=1000L;
        int score=wanted.score(name,topic,row.optString("description",""),at,length,arte);
        if(score<=0)return;
        String site=row.optString("url_website","");
        String webId=arte?ArteGuide.linkedId(site):"";
        String plain=Catalogue.stripVersion(name);
        String identity=webId.isEmpty()?ReplayRules.norm(plain)+"|"+ReplayRules.norm(topic)+"|"+at:webId;
        List<String> links=new ArrayList<>();
        for(String key:new String[]{"url_video_hd","url_video","url_video_low"}){
            String url=row.optString(key,"");
            if(!ReplayProbe.media(url))continue;
            String id=arte?ArteGuide.linkedId(url):"";
            if(!webId.isEmpty()&&!id.isEmpty()&&!id.equals(webId))continue;
            links.add(url);
        }
        if(links.isEmpty()&&webId.isEmpty())return;
        Edition entry=editions.computeIfAbsent(identity,Edition::new);
        entry.rank=Math.max(entry.rank,score);
        if(!webId.isEmpty())entry.arteIds.add(webId);
        for(String link:links){
            String id=arte?ArteGuide.linkedId(link):"";
            if(!id.isEmpty())entry.arteIds.add(id);
            if(plain.equals(name.trim()))entry.regular.add(link);
            else entry.accessible.add(link);
        }
    }
    Edition winner(){
        Catalogue.Best b=new Catalogue.Best();
        for(Edition e:editions.values())b.offer(0,e.rank,e.identity);
        ambiguous=b.ambiguous;
        return b.choice()<0?null:editions.get(b.signature);
    }
}
