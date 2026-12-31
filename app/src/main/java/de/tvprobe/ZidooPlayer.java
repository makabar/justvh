package de.tvprobe;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import java.net.Proxy;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.JSONObject;

/** Explicit playback hand-off. No chooser, generic player or TVHeadend credentials. */
final class ZidooPlayer {
    static final int REQUEST=6099;
    static final String NAME="Zidoo Z9X";
    static boolean enabled(){
        return ZidooRules.isZ9x(Build.MODEL,Build.PRODUCT,
            Build.DEVICE);
    }
    private static final ComponentName MOVIE=new ComponentName("com.android.gallery3d","com.android.gallery3d.app.MovieActivity");
    static boolean available(Context context){
        try{
            ActivityInfo info=context.getPackageManager().getActivityInfo(MOVIE,0);
            return info.enabled&&info.exported&&info.applicationInfo.enabled&&
                (info.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
        }catch(PackageManager.NameNotFoundException|RuntimeException missing){return false;}
    }
    static void launch(Activity host,String url,String title,boolean live,long offset){
        if(!available(host))throw new ActivityNotFoundException();
        Intent intent=new Intent(Intent.ACTION_VIEW).setComponent(MOVIE)
            .setDataAndType(Uri.parse(url),ZidooRules.mime(url,live))
            .putExtra(Intent.EXTRA_TITLE,title).putExtra("title",title).putExtra("forcename",title)
            .putExtra("return_result",true).putExtra("from_start",offset<=0);
        if(offset>0){
            int ms=(int)Math.min(offset,Integer.MAX_VALUE);
            intent.putExtra("position",ms).putExtra("extra_position",offset)
                  .putExtra("startfrom",ms).putExtra("forceresume",true);
        }
        host.startActivityForResult(intent,REQUEST);
        android.util.Log.i("JusTVH","Z9X native player requested");
    }
    static long result(Intent data){
        try{
            Bundle values=data==null?null:data.getExtras();
            if(values!=null)return ZidooRules.mark(number(values,"position"),number(values,"duration"),
                "playback_completion".equals(values.getString("end_by")));
        }catch(RuntimeException ignored){}
        return -1;
    }
    private static long number(Bundle values,String key){
        Object v=values.get("extra_"+key);
        if(!(v instanceof Number))v=values.get(key);
        return v instanceof Number?((Number)v).longValue():-1;
    }

    /** Poll only while playing a recording. Never send the stream address or credentials to the control API. */
    static final class Watch implements AutoCloseable {
        private static final OkHttpClient STATUS=new OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .callTimeout(1300,TimeUnit.MILLISECONDS).build();
        private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
        private final String url;
        private volatile boolean closed;
        private int misses;
        volatile long bookmark=-1;
        Watch(String url){
            this.url=url;
            timer.scheduleWithFixedDelay(this::sample,2,3,TimeUnit.SECONDS);
        }
        private void sample(){
            if(closed)return;
            Request req=new Request.Builder().url("http://127.0.0.1:9529/ZidooVideoPlay/getPlayStatus").build();
            try(Response response=STATUS.newCall(req).execute()){
                if(response.isSuccessful()){
                    JSONObject json=new JSONObject(response.peekBody(65536).string());
                    JSONObject video=json.optJSONObject("video");
                    if(json.optInt("status")==200&&video!=null&&
                       ZidooRules.sameVideo(url,video.optString("path"))&&video.optInt("status")==1){
                        long mark=ZidooRules.mark(video.optLong("currentPosition",-1),video.optLong("duration",-1),false);
                        if(mark>=0&&!closed)bookmark=mark;
                        misses=0;return;
                    }
                }
            }catch(Exception ignored){}
            if(++misses>=8)close();
        }
        @Override public void close(){closed=true;timer.shutdownNow();}
    }
}
