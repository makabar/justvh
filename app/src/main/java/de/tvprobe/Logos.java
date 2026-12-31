package de.tvprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;

final class Logos {
    private static final int LIMIT=2097152;
    private static final long FRESH_MS=6*60*60*1000L;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor pool=new ThreadPoolExecutor(2,2,30L,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(128));
    private static final int MAX_PENDING=128, MAX_WAITERS=64, MAX_FAILURES=512;
    private final Set<Call> calls=Collections.newSetFromMap(new ConcurrentHashMap<Call,Boolean>());
    private final SharedPreferences tones;
    private volatile int generation;
    private final LruCache<String,Art> cache=new LruCache<String,Art>(4*1024*1024){
        @Override protected int sizeOf(String k,Art a){return a.bitmap.getByteCount();}
    };
    private final Map<String,List<WeakReference<Slot>>> pending=new HashMap<>();
    private final Map<String,Long> failures=new LinkedHashMap<>();
    Logos(Context c){pool.allowCoreThreadTimeOut(true);tones=c.getSharedPreferences("picon-tones",Context.MODE_PRIVATE);}

    static final class Art {
        final Bitmap bitmap;
        final Rect source;
        final long analysis;
        final long loaded=SystemClock.elapsedRealtime();
        Art(Bitmap b,long p){
            bitmap=b;analysis=p;
            source=new Rect(LogoTone.bound(p,0),LogoTone.bound(p,1),LogoTone.bound(p,2),LogoTone.bound(p,3));
        }
    }

    /** The only content in the reserved slot is either the logo or the fallback text. */
    static final class Slot {
        final View owner;
        final String initials;
        final int override;
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final RectF rect=new RectF();
        Art art;
        Slot(View v,String name,int mode){
            owner=v;override=mode;
            String cleaned=name.trim();
            initials=cleaned.substring(0,cleaned.offsetByCodePoints(0,Math.min(4,cleaned.codePointCount(0,cleaned.length()))));
            brush.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            brush.setTextAlign(Paint.Align.CENTER);
        }
        void draw(Canvas canvas,float x,float y,float width,float height,int surface,int textColor){
            float cx=x+width*.5f,cy=y+height*.5f;
            if(art==null){
                brush.setColor(textColor);brush.setTextSize(Math.min(height*.49f,width*.30f));
                float line=brush.measureText(initials);
                if(line>width)brush.setTextSize(brush.getTextSize()*width/line);
                canvas.drawText(initials,cx,cy-(brush.ascent()+brush.descent())*.5f,brush);
                return;
            }
            int plate=LogoTone.background(art.analysis,surface,override);
            float inset=Math.min(width,height)*.092f;
            Rect src=art.source;
            float scale=Math.min((width-2*inset)/src.width(),(height-2*inset)/src.height());
            float halfW=.5f*src.width()*scale,halfH=.5f*src.height()*scale;
            if(plate!=LogoTone.CLEAR){
                float r=inset*.94f;
                brush.setColor(plate==LogoTone.LIGHT?LogoTone.LIGHT_COLOR:LogoTone.DARK_COLOR);
                canvas.drawRoundRect(cx-halfW-inset,cy-halfH-inset,cx+halfW+inset,cy+halfH+inset,r,r,brush);
            }
            brush.setColor(Color.WHITE);
            rect.set(cx-halfW,cy-halfH,cx+halfW,cy+halfH);
            canvas.drawBitmap(art.bitmap,src,rect,brush);
        }
    }
    static final class Icon extends View {
        Slot slot;
        final int surface,foreground;
        float boxWidth,boxHeight;
        public Icon(Context c){this(c,Color.TRANSPARENT,Color.WHITE);}
        Icon(Context c,int s,int fg){super(c);surface=s;foreground=fg;}
        @Override protected void onDraw(Canvas canvas){
            if(slot==null)return;
            float w=boxWidth>0?Math.min(getWidth(),boxWidth):getWidth();
            float h=boxHeight>0?Math.min(getHeight(),boxHeight):getHeight();
            slot.draw(canvas,(getWidth()-w)/2f,(getHeight()-h)/2f,w,h,surface,foreground);
        }
    }
    Slot bind(Server source,View owner,String name,boolean textOnly,int override,String... refs){
        Slot slot=new Slot(owner,name,override);
        String suffix=textOnly?"":Picon.path(refs);
        if(suffix.isEmpty())return slot;
        String key=source.ep.base+suffix;
        Art cached=cache.get(key);
        long now=SystemClock.elapsedRealtime();
        slot.art=cached;
        if(cached!=null&&now-cached.loaded<FRESH_MS)return slot;
        if(failures.getOrDefault(key,0L)>now)return slot;
        List<WeakReference<Slot>> queue=pending.get(key);
        if(queue!=null){
            queue.removeIf(ref->ref.get()==null);
            if(queue.size()<MAX_WAITERS)queue.add(new WeakReference<>(slot));return slot;
        }
        if(pending.size()>=MAX_PENDING||pool.isShutdown())return slot;
        List<WeakReference<Slot>> targets=new ArrayList<>();
        targets.add(new WeakReference<>(slot));pending.put(key,targets);
        int version=generation;
        try{pool.execute(()->{
            if(version!=generation)return;
            Art result=null;
            Call call=null;
            try{
                call=source.client.newCall(new Request.Builder().url(key).build());
                calls.add(call);
                if(version!=generation){call.cancel();return;}
                try(Response r=call.execute()){
                    ResponseBody body=r.body();
                    if(r.isSuccessful()&&body!=null&&body.contentLength()<=LIMIT&&
                            !body.source().request(LIMIT+1L)&&version==generation)
                        result=decode(body.bytes(),version);
                }
            }catch(Exception ignored){}finally{if(call!=null)calls.remove(call);}
            if(version!=generation)return;
            Art done=result;
            handler.post(()->{
                if(version!=generation)return;
                pending.remove(key);
                if(done==null){
                    if(failures.size()>=MAX_FAILURES)failures.remove(failures.keySet().iterator().next());
                    failures.put(key,SystemClock.elapsedRealtime()+60000);return;
                }
                cache.put(key,done);failures.remove(key);
                for(WeakReference<Slot> ref:targets){
                    Slot v=ref.get();if(v!=null){v.art=done;v.owner.invalidate();}
                }
            });
        });}catch(RejectedExecutionException ignored){pending.remove(key);}
        return slot;
    }
    private Art decode(byte[] data,int version){
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,opts);
        if(opts.outWidth<=0||opts.outHeight<=0||opts.outWidth>16384||opts.outHeight>16384)return null;
        opts.inJustDecodeBounds=false;opts.inSampleSize=1;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        while(opts.outWidth/opts.inSampleSize>248||opts.outHeight/opts.inSampleSize>184)opts.inSampleSize*=2;
        Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,opts);
        if(b==null)return null;
        int w=b.getWidth(),h=b.getHeight();
        String key=LogoTone.key(data,w,h);
        long analysis;
        synchronized(this){
            if(version!=generation)return null;
            analysis=tones.getLong(key,-1);
            if(analysis==-1){
                int[] pixels=new int[w*h];
                b.getPixels(pixels,0,w,0,0,w,h);
                analysis=LogoTone.analyze(pixels,w,h);
                tones.edit().putLong(key,analysis).apply();
            }
        }
        return analysis==0?null:new Art(b,analysis);
    }
    private void reset(){
        generation++;pool.getQueue().clear();for(Call call:calls)call.cancel();
        pending.clear();cache.evictAll();failures.clear();
    }
    void trim(boolean hidden){
        if(hidden)cache.evictAll();
        else cache.trimToSize(cache.maxSize()/2);
    }
    void changeServer(){reset();}
    synchronized void clear(){reset();tones.edit().clear().apply();}
    void close(){reset();pool.shutdownNow();handler.removeCallbacksAndMessages(null);}
}
