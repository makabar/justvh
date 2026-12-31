package de.tvprobe;
import org.json.*;
import java.util.*;

/** TVHeadend JSON API, dvr/autorec. All user-supplied titles are literal. */
final class Series {
    static final String TAG="JusTVH / AutoRec";
    final String uuid,channel,title,name,owner,comment,config;
    final boolean enabled;
    Series(JSONObject o)throws Exception{
        uuid=Endpoint.id(o.getString("uuid"));channel=o.optString("channel");
        title=o.optString("title");name=o.optString("name");owner=o.optString("owner");
        config=o.optString("config_name");comment=o.optString("comment");
        enabled=o.optBoolean("enabled",o.optInt("enabled",1)!=0);
    }
    boolean ours(){return TAG.equals(comment)&&!channel.isEmpty()&&!title.isEmpty();}
    boolean matches(Series s){
        return s!=null&&uuid.equals(s.uuid)&&ours()&&s.ours()&&channel.equals(s.channel)
            &&name.equals(s.name)&&owner.equals(s.owner)&&config.equals(s.config)&&title.equals(s.title);
    }
    static Map<String,Series> list(Server server,NetJob job)throws Exception{
        JSONObject page=new JSONObject(server.getWith(server.client,"api/dvr/autorec/grid?limit=2000",job));
        JSONArray data=page.getJSONArray("entries");
        if(page.optInt("totalCount",data.length())>data.length())throw new Server.Problem(Words.text(R.string.ui_too_many_series_rules_check_tvheaden_375));
        Map<String,Series> result=new LinkedHashMap<>();
        for(int i=0;i<data.length();i++){Series rule=new Series(data.getJSONObject(i));result.put(rule.uuid,rule);}
        return result;
    }
    static boolean exists(Collection<Series> data,String channel,String title){
        for(Series r:data)if((r.channel.isEmpty()||channel.equals(r.channel))&&
            (r.title.equalsIgnoreCase(GuideLogic.exact(title))||r.title.equalsIgnoreCase(title)||r.title.equalsIgnoreCase(GuideLogic.literal(title))))return true;
        return false;
    }
    static void create(Server server,Show s,String profile)throws Exception{
        String id=Endpoint.id(s.channel),title=s.title;
        if(title.trim().isEmpty()||title.length()>240||title.matches("(?s).*\\p{Cntrl}.*")||s.stop<=Show.now())
            throw new Server.Problem(Words.text(R.string.ui_invalid_title_or_programme_expired_376));
        if(exists(list(server,null).values(),id,title))throw new Server.Problem(Words.text(R.string.ui_series_rule_already_exists_check_the_377));
        JSONObject conf=new JSONObject().put("name",title).put("channel",id).put("title",GuideLogic.exact(title))
            .put("comment",TAG).put("enabled",true).put("fulltext",false);
        if(!profile.isEmpty())conf.put("config_name",Endpoint.id(profile));
        server.post("dvr/autorec/create","conf",conf.toString(),profile);
        for(Series r:list(server,null).values())if(r.ours()&&r.enabled&&r.channel.equals(id)&&r.title.equals(GuideLogic.exact(title)))return;
        throw new Server.Problem(Words.text(R.string.ui_series_rule_not_confirmed_check_tvhe_378));
    }
    void retitle(Server server,String value)throws Exception{
        if(value.isEmpty()||value.length()>240||value.matches("(?s).*\\p{Cntrl}.*"))
            throw new Server.Problem(Words.text(R.string.ui_invalid_title_or_programme_expired_376));
        Map<String,Series> all=list(server,null);
        Series fresh=all.remove(uuid);
        if(!matches(fresh)||fresh.enabled!=enabled)
            throw new Server.Problem(Words.text(R.string.ui_rule_changed_or_no_longer_present_379));
        if(exists(all.values(),channel,value))
            throw new Server.Problem(Words.text(R.string.ui_series_rule_already_exists_check_the_377));
        String pattern=GuideLogic.exact(value);
        JSONObject update=new JSONObject().put("uuid",uuid).put("title",pattern).put("name",value);
        server.post("idnode/save","node",update.toString());
        Series check=list(server,null).get(uuid);
        if(check==null||!check.ours()||!value.equals(check.name)||!pattern.equals(check.title)
                ||!channel.equals(check.channel)||check.enabled!=enabled)
            throw new Server.Problem(Words.text(R.string.ui_change_not_confirmed_check_tvheadend_380));
    }
    void change(Server server,boolean delete)throws Exception{
        Series fresh=list(server,null).get(uuid);
        if(!matches(fresh)||enabled!=fresh.enabled)throw new Server.Problem(Words.text(R.string.ui_rule_changed_or_no_longer_present_379));
        if(delete)server.post("idnode/delete","uuid",uuid);
        else server.post("idnode/save","node",new JSONObject().put("uuid",uuid).put("enabled",!enabled).toString());
        Series check=list(server,null).get(uuid);
        if(delete?check!=null:!matches(check)||check.enabled==enabled)throw new Server.Problem(Words.text(R.string.ui_change_not_confirmed_check_tvheadend_380));
    }
}
