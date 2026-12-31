package de.tvprobe;

import org.json.*;
import java.util.*;
import static de.tvprobe.Words.text;

/** The public model is an allow-list. Keep credentials and device-specific state out of it. */
final class PhoneForm {
    final JSONObject model=new JSONObject();
    private final JSONArray fields=new JSONArray();
    private final Map<String,int[]> limits=new LinkedHashMap<>();
    private final JSONObject current;
    final boolean boot;
    private int group;
    private final MainActivity tv;
    PhoneForm(MainActivity tv,JSONObject current)throws Exception{
        this.tv=tv;
        this.current=current;
        boot=BootReceiver.permitted(tv);
        JSONObject labels=new JSONObject();
        model.put("lang",Words.locale.getLanguage()).put("labels",labels).put("fields",fields)
            .put("groups",new JSONArray(Arrays.asList(tv.sections).subList(0,8))).put("boot",boot);
        model.put("miTv",tv.miPlayerSetup()).put("zidooDevice",tv.zidooDevice).put("zidoo",tv.useNativePlayer).put("zidooHelp",text(R.string.zidoo_help));
        if(tv.miPlayerSetup()&&!tv.runningPlayer().isEmpty())
            model.put("playing",text(R.string.ui_active_100)+" · "+tv.runningPlayer());
        model.put("hasPassword",!current.optString("pw").isEmpty());
        labels.put("password",text(R.string.ui_password_171));
        labels.put("bootHelp",text(R.string.boot_permission_missing));
        labels.put("profileDefault",text(R.string.ui_server_default_138));
        labels.put("open",text(R.string.phone_open));
        labels.put("manual",text(R.string.phone_manual));
        labels.put("scan",text(R.string.phone_scan));
        labels.put("network",text(R.string.phone_network));
        labels.put("review",text(R.string.phone_review));
        labels.put("closed",text(R.string.phone_closed));
        labels.put("invalid",text(R.string.phone_invalid));
        labels.put("backup",text(R.string.phone_backup));
        labels.put("download",text(R.string.phone_download));
        labels.put("upload",text(R.string.phone_upload));
        labels.put("cancelImport",text(R.string.phone_cancel_import));
        labels.put("unlockImport",text(R.string.phone_unlock_import));
        labels.put("protect",text(R.string.phone_protect));
        labels.put("secure",text(R.string.phone_secure));
        labels.put("help",text(R.string.phone_help));
        labels.put("keep",text(R.string.phone_keep));
        labels.put("send",text(R.string.phone_send));
        labels.put("sent",text(R.string.phone_sent));
        labels.put("loaded",text(R.string.phone_loaded));
        labels.put("retry",text(R.string.phone_retry));
        labels.put("finish",text(R.string.phone_finish));
        labels.put("again",text(R.string.phone_again));
        labels.put("need",text(R.string.phone_need));
        field("url",text(R.string.ui_server_url_host_or_ip_optional_port__167),"",512);
        field("port",text(R.string.ui_web_port_port_in_url_takes_precedenc_168),"9981",5);
        field("htsp",text(R.string.ui_htsp_port_connectivity_test_169),"9982",5);
        field("user",text(R.string.ui_username_170),"",128);
        field("name",text(R.string.ui_connection_name_172),text(R.string.ui_living_room_173),128);
        field("timeout",text(R.string.ui_connection_timeout_in_seconds_2_to_4_174),"8",2);
        field("profile",text(R.string.ui_streaming_profile_190).replace("·","").trim(),"",128);
        JSONArray profiles=new JSONArray();
        if(tv.server!=null)for(String p:tv.server.profiles)if(!p.isEmpty())profiles.put(p);
        model.put("profiles",profiles);
        JSONObject configs=new JSONObject();
        if(tv.server!=null)synchronized(tv.server.dvrProfiles){
            for(Map.Entry<String,String> p:tv.server.dvrProfiles.entrySet())configs.put(p.getKey(),p.getValue());
        }
        model.put("configs",configs);
        group=1;
        if(tv.miPlayerSetup())choice("engine",text(R.string.label_player),"Media3","LibVLC",text(R.string.ui_automatic_271)+" · Media3");
        else choice("engine",text(R.string.label_player),"Media3","LibVLC");
        choice("pictureMode",text(R.string.ui_libvlc_video_output_268),new String[]{text(R.string.ui_automatic_271),text(R.string.ui_android_direct_399),text(R.string.ui_opengl_es_hardware_400),text(R.string.ui_opengl_es_software_401),text(R.string.ui_as_in_0_1_0_402)});
        choice("deint",text(R.string.label_deinterlace),new String[]{text(R.string.ui_player_default_403),text(R.string.ui_off_98),text(R.string.ui_automatic_271),text(R.string.ui_yadif_2_404),text(R.string.ui_yadif_405),text(R.string.ui_bob_406),text(R.string.ui_linear_407),text(R.string.ui_blend_408)});
        range("buffer",text(R.string.ui_libvlc_network_buffer_269),Zap.BUFFER_MS,100,3000,100," ms");
        choice("output",text(R.string.ui_libvlc_audio_output_270),text(R.string.ui_automatic_271),"PCM",text(R.string.label_passthrough));
        range("audioDelay",text(R.string.ui_libvlc_audio_video_sync_272),0,-2000,2000,25," ms");
        choice("audioLang",text(R.string.ui_audio_language_273),Words.streamLanguages());
        choice("subLang",text(R.string.ui_subtitle_language_274),Words.streamLanguages());
        choice("subtitles",text(R.string.ui_subtitles_275),text(R.string.ui_off_98),text(R.string.ui_automatic_271));
        choice("stats",text(R.string.ui_show_start_time_and_player_276),text(R.string.ui_off_98),text(R.string.ui_on_97));
        choice("reuseLive",text(R.string.reuse_player),text(R.string.ui_off_98),text(R.string.ui_on_97));
        group=2;
        range("transparency",text(R.string.ui_interface_transparency_282),tv.transparency(),0,60,1," %");
        choice("autoReadSpeed",text(R.string.ui_scroll_speed_287),text(R.string.ui_slow_288),text(R.string.ui_medium_289),text(R.string.ui_fast_290));
        choice("bootStart",text(R.string.boot_start),text(R.string.ui_off_98),text(R.string.ui_on_97));
        choice("uiLanguage",text(R.string.ui_language_278),Words.menuLanguages());
        choice("theme",text(R.string.ui_colour_scheme_279),text(R.string.ui_dark_280),text(R.string.ui_light_281),text(R.string.language_system));
        choice("still",text(R.string.ui_animations_283),text(R.string.ui_on_97),text(R.string.ui_off_98));
        choice("autoRead",text(R.string.ui_automatic_scrolling_284),text(R.string.ui_off_98),text(R.string.ui_on_97));
        range("autoReadDelay",text(R.string.ui_start_scrolling_after_285),5,1,60,1,text(R.string.ui_sec_286));
        range("seconds",text(R.string.ui_info_bar_291),5,1,30,1,text(R.string.ui_sec_286));
        range("fade",text(R.string.ui_fade_duration_292),600,100,2000,100," ms");
        range("listSec",text(R.string.ui_hide_channel_list_after_293),15,5,120,5,text(R.string.ui_sec_286));
        idle(PanelIdle.MENU,R.string.hide_menu_after);
        idle(PanelIdle.EPG,R.string.hide_epg_after);
        choice("textLogos",text(R.string.ui_channel_logos_294),"TVHeadend",text(R.string.ui_short_name_295));
        choice("logoPlate",text(R.string.ui_logo_background_296),text(R.string.ui_automatic_271),text(R.string.label_transparent),text(R.string.ui_light_281),text(R.string.ui_dark_280));
        group=3;
        choice("hideAll",text(R.string.ui_channel_list_224),text(R.string.group_all),text(R.string.group_only));
        choice("side",text(R.string.list_layout),text(R.string.layout_centre),text(R.string.ui_side_panel_like_tvos_300));
        choice("denseRows",text(R.string.ui_visible_channels_301),"10","12");
        choice("hideCount",text(R.string.ui_show_channel_count_in_bouquet_302),text(R.string.ui_on_97),text(R.string.ui_off_98));
        choice("numberMode",text(R.string.ui_channel_numbers_303),new String[]{text(R.string.ui_from_tvheadend_409),text(R.string.ui_sequential_from_1_410),text(R.string.ui_hide_411)});
        choice("cross",text(R.string.ui_at_end_of_bouquet_304),text(R.string.ui_stay_in_bouquet_305),text(R.string.ui_switch_bouquet_306));
        range("digitWait",text(R.string.ui_digit_entry_timeout_307),1600,400,4000,200," ms");
        group=4;
        choice("guideScale",text(R.string.guide_span),"3 h","2 h","4 h","6 h");
        choice("restart",text(R.string.ui_start_over_18),text(R.string.ui_off_98),text(R.string.ui_tvh_links_only_309),text(R.string.ui_tvh_catch_up_310),text(R.string.ui_individual_videos_only_311));
        range("refresh",text(R.string.ui_refresh_guide_315),60,30,300,30,text(R.string.ui_sec_286));
        range("days",text(R.string.guide_days),7,1,14,1,text(R.string.ui_days_316));
        group=6;
        choice("simpleRemote",text(R.string.play_button),text(R.string.ui_with_play_button_317),text(R.string.ui_no_play_button_red_318),text(R.string.ui_no_play_button_hold_right_319));
        choice("toggleZero",text(R.string.ui_last_channel_key_0_320),text(R.string.ui_on_97),text(R.string.ui_off_98));
        choice("toggleRemote",text(R.string.ui_last_channel_alternative_key_321),text(R.string.ui_off_98),text(R.string.ui_hold_down_322));
        group=7;
        choice("smartEnabled",text(R.string.ui_smart_home_events_325),text(R.string.ui_off_98),text(R.string.ui_on_97));
        range("smartMax",text(R.string.ui_maximum_display_time_326),30,5,300,5,text(R.string.ui_sec_286));
        choice("smartMode",text(R.string.ui_display_327),text(R.string.ui_automatic_live_photo_text_328),text(R.string.ui_text_only_329),text(R.string.ui_photo_text_330));
        choice("smartPosition",text(R.string.label_position),text(R.string.ui_top_right_331),text(R.string.ui_top_left_332),text(R.string.ui_bottom_right_333),text(R.string.ui_bottom_left_334));
        range("smartWidth",text(R.string.ui_window_width_335),30,20,40,5," %");
        choice("smartAspect",text(R.string.ui_camera_aspect_ratio_336),text(R.string.ui_automatic_271),"4:3","16:9");
        choice("smartAudio",text(R.string.ui_camera_audio_337),text(R.string.ui_off_98),text(R.string.ui_on_97));
        group=5;
        range("pre",text(R.string.ui_start_padding_141),0,0,120,1,text(R.string.ui_min_5));
        range("post",text(R.string.ui_end_padding_142),0,0,180,1,text(R.string.ui_min_5));

        String[] priorities=new String[7];
        for(int i=0;i<7;i++)priorities[i]=tv.priority(i);
        choice("pri",text(R.string.ui_priority_143),priorities);
        field("dvrConfig",text(R.string.ui_recording_profile_144),"",32);
    }
    private void field(String key,String label,String fallback,int len)throws Exception{
        String value=key.equals("dvrConfig")?tv.prefs.getString(key,""):current.optString(key,fallback);
        fields.put(new JSONObject().put("key",key).put("label",label).put("group",group).put("value",value).put("len",len));
    }
    private void idle(String key,int label)throws Exception{
        item(key,text(label),PanelIdle.DEFAULT,0,PanelIdle.MAX,PanelIdle.STEP,text(R.string.ui_sec_286))
            .put("off",text(R.string.ui_off_98));
    }
    private void choice(String key,String label,String... options)throws Exception{
        int def=key.equals("engine")||key.equals("autoReadSpeed")?1:key.equals("pri")?6:0;
        item(key,label,def,0,options.length-1,1,"").put("options",new JSONArray(Arrays.asList(options)));
    }
    private void range(String key,String label,int def,int min,int max,int step,String unit)throws Exception{
        item(key,label,def,min,max,step,unit);
    }
    private JSONObject item(String key,String label,int def,int min,int max,int step,String unit)throws Exception{
        limits.put(key,new int[]{min,max,step});
        int value=key.equals("engine")?tv.phonePlayer():key.equals("simpleRemote")?tv.playKey():tv.n(key,def);
        if(value<min||value>max||(value-min)%step!=0)value=def;
        if(key.equals("bootStart")&&!boot)value=0;
        JSONObject row=new JSONObject().put("key",key).put("label",label).put("group",group)
            .put("value",value).put("min",min).put("max",max).put("step",step).put("unit",unit.trim());
        fields.put(row);return row;
    }
    static final class Draft {
        final JSONObject connection=new JSONObject();
        final Map<String,Integer> prefs=new LinkedHashMap<>();
        String recording;
        final List<String> changes=new ArrayList<>();
    }
    private static String string(JSONObject o,String k,int len)throws Exception{
        Object v=o.get(k);
        if(!(v instanceof String)||((String)v).length()>len||((String)v).matches("(?s).*[\\p{Cntrl}\\p{Cf}].*"))
            throw new IllegalArgumentException();
        return (String)v;
    }
    Draft validate(String input)throws Exception{
        JSONObject o=new JSONObject(input);
        if(o.length()!=fields.length()+2)throw new IllegalArgumentException();
        Draft d=new Draft();
        JSONObject c=d.connection;
        for(int i=0;i<fields.length();i++){
            JSONObject row=fields.getJSONObject(i);
            String key=row.getString("key");
            int[] range=limits.get(key);
            if(range==null){
                String v=string(o,key,row.getInt("len")).trim();
                if(key.equals("dvrConfig"))d.recording=v.isEmpty()?"":Endpoint.id(v);
                else if(key.equals("timeout")){
                    int t=Integer.parseInt(v);
                    if(t<2||t>45)throw new IllegalArgumentException();
                    c.put(key,t);
                }else c.put(key,v);
                if(!row.getString("value").equals(v))d.changes.add(row.getString("label")+"  ·  "+v);
            }else{
                Object value=o.get(key);
                if(!(value instanceof Integer))throw new IllegalArgumentException();
                int v=(Integer)value;
                if(v<range[0]||v>range[1]||(v-range[0])%range[2]!=0||key.equals("bootStart")&&!boot&&v!=0)
                    throw new IllegalArgumentException();
                if(key.equals("simpleRemote"))v=ZidooRules.playKey(tv.zidooDevice,v);
                d.prefs.put(key,v);
                if(v!=row.getInt("value"))d.changes.add(row.getString("label")+"  ·  "+
                    (row.has("options")?row.getJSONArray("options").getString(v):
                    v==0&&row.has("off")?row.getString("off"):v+" "+row.getString("unit")));
            }
        }
        new Endpoint(c.getString("url"),c.getString("port"));
        if(!c.getString("port").isEmpty())Endpoint.port(c.getString("port"));
        Endpoint.port(c.getString("htsp"));
        String pw=string(o,"pw",512);
        if(!(o.get("keep") instanceof Boolean))throw new IllegalArgumentException();
        if(o.getBoolean("keep")){
            if(!pw.isEmpty())throw new IllegalArgumentException();
            for(String k:new String[]{"url","port","user"})if(!current.optString(k).equals(c.getString(k)))throw new IllegalArgumentException();
            pw=current.optString("pw");
        }else if(!pw.equals(current.optString("pw")))d.changes.add(text(R.string.ui_password_171)+"  ·  ••••");
        c.put("pw",pw);
        return d;
    }
}
