package de.tvprobe;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;
import de.tvprobe.RemoteHint.Key;
import de.tvprobe.MenuIcon.Kind;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class MainActivity extends Activity {
    // Keep the on-device engine policy separate from the portable preferences.
    final boolean zidooDevice=ZidooPlayer.enabled();
    boolean useNativePlayer;
    private final boolean miTv=Startup.miTv(Build.MODEL,Build.DEVICE);
    private boolean compatibilityPlayer;
    private boolean userPickedPlayer;
    private void loadPlayer(){
        userPickedPlayer=false;
        compatibilityPlayer=Startup.protectVideo(miTv,zidooDevice,flag("miPlayerChoice53"));
        engine=zidooDevice?1:compatibilityPlayer?0:n("engine",1);
    }
    boolean miPlayerSetup(){return miTv&&!zidooDevice;}
    int phonePlayer(){return miPlayerSetup()&&compatibilityPlayer?2:engine;}
    private void pickPlayer(int selected){
        compatibilityPlayer=false;
        userPickedPlayer=true;
        engine=selected;
    }
    private static final String BUILD_MARK="B"+BuildConfig.VERSION_CODE+" ";
    private void liveMark(String step){
        if(miTv&&movie==null)BootReceiver.mark(BUILD_MARK+step);
    }
    private ZidooCodecs codecs=new ZidooCodecs();
    private boolean nativeInstalled;
    private int deviceMode(){return n("zidooMode",0);}
    private boolean wantsNative(String codec){
        return zidooDevice&&deviceMode()!=2&&ZidooRules.preferNative(deviceMode()==1,nativeInstalled,codecs.types,codec);
    }
    private void configureZidoo(ZidooCodecs discovered){
        if(!zidooDevice)return;
        codecs=discovered;
        nativeInstalled=ZidooPlayer.available(this);
        engine=1;
        useNativePlayer=restoreList||wantsNative(null);
        android.util.Log.i("JusTVH","Z9X system player available="+nativeInstalled);
    }
    private int videoMode(){return zidooDevice?0:n("pictureMode",0);}
    private String deviceChoice(){
        return deviceMode()==1&&nativeInstalled?ZidooPlayer.NAME:deviceMode()==2?"LibVLC · MediaCodec":
            Words.text(R.string.ui_automatic_271)+" · "+(wantsNative(null)?ZidooPlayer.NAME:"LibVLC");
    }
    private void handOff(){
        stopPlayback();
        useNativePlayer=true;
        retries=1; // obtain a fresh TVHeadend ticket for the second consumer
        if(online==null){nativeLoading();requestStream(false);}else startOnline();
    }
    private void videoOutput(int seq){
        if(seq!=epoch||!active||!loading()||vlc==null)return;
        if(zidooDevice){
            applyDelay();checkDelaySoon();
            String codec="";
            try{
                Media.VideoTrack track=vlc.getCurrentVideoTrack();
                if(track!=null)codec=track.codec;
            }catch(RuntimeException ignored){}
            android.util.Log.i("JusTVH","Z9X LibVLC video output "+ZidooRules.mimeOf(codec));
            if(wantsNative(codec)&&(video()||inTransport())){handOff();return;}
        }
        ready(seq,Words.text(R.string.ui_video_output_active_231));
    }
    private boolean nativeAway,nativePaused,restoreList,restoreArchive;
    private long nativeResult=-1;
    private ZidooPlayer.Watch nativeWatch;

    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        // Preserve only a genuine return from the external player in this same boot.
        if(nativeAway){
            out.putBoolean("nativeHandoff",true);
            out.putInt("handoffBoot",bootCount());
            out.putBoolean("nativeRecording",movie!=null&&online==null);
        }
    }
    @Override protected void onPause(){
        if(nativeAway)nativePaused=true;
        super.onPause();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==ZidooPlayer.REQUEST&&nativeAway)nativeResult=ZidooPlayer.result(data);
    }
    @Override protected void onResume(){
        super.onResume();
        if(nativeAway&&nativePaused){
            android.util.Log.i("JusTVH","Z9X returned to JusTVH");
            returnFromNative();
        }
    }
    private void returnFromNative(){
        boolean recording=movie!=null&&online==null;
        long mark=nativeResult;
        if(nativeWatch!=null){
            nativeWatch.close();
            if(mark<0)mark=nativeWatch.bookmark;
            nativeWatch=null;
        }
        if(recording&&nativeAway&&mark>=0)prefs.edit().putLong(bookmark(movie),mark).apply();
        nativeAway=nativePaused=false;nativeResult=-1;
        stopPlayback();movie=null;online=null;resumeMs=0;message="";
        if(recording){
            if(archiveReturn==null)library(0,this::menu);else drawArchive();
        }else channels();
    }
    private void nativeLoading(){
        String title=movie==null?stationLabel(channel):movie.title;
        panel("zLoading",ZidooPlayer.NAME,title,660);
        action(Words.text(R.string.ui_cancel_94),this::returnFromNative).requestFocus();
    }
    private void nativeError(String reason){
        stopPlayback();
        panel("zFailed",ZidooPlayer.NAME+"   ·   "+Words.text(R.string.ui_playback_failed_218),reason,740);
        action(Words.text(R.string.ui_try_again_220),this::restartPlayer).requestFocus();
        action(Words.text(movie!=null&&online==null?R.string.ui_recordings_225:R.string.ui_channel_list_224),this::returnFromNative);
    }
    private void nativeLaunch(int seq,String url){
        if(!active||seq!=epoch||nativeAway||!page.equals("zLoading"))return;
        if(online==null?!ZidooRules.valid(url,server.ep.base,server.anon,movie!=null)
                :online.window||!ReplayRules.safe(url)){
            nativeError(Words.text(R.string.ui_stream_destination_not_allowed_390));return;
        }
        if(startTimeout!=null){ui.removeCallbacks(startTimeout);startTimeout=null;}
        pendingStream=false;
        String title=movie==null?server.stations.get(channel).name:movie.title;
        try{
            ZidooPlayer.launch(this,url,title,movie==null,resumeMs);
        }catch(RuntimeException missing){
            android.util.Log.w("JusTVH","Z9X launch failed: "+missing.getClass().getSimpleName());
            nativeError(Words.text(R.string.zidoo_missing));return;
        }
        nativeAway=true;nativePaused=false;nativeResult=-1;page="zPlayer";
        if(movie==null){
            String station=server.stations.get(channel).id,group=nav.groups.get(nav.active).key;
            seen(station,group);
            prefs.edit().putString("station",station).putString("group",group).apply();
        }else if(online==null)nativeWatch=new ZidooPlayer.Watch(url);
    }
    FrameLayout root,screen,layer;
    SmartEvents smart;
    CameraPopup smartPopup;
    boolean rightHeld;
    String rightPage;
    final Runnable rightLong=this::handleRightLong;
    private void handleRightLong(){ if(!active||rightPage==null||!page.equals(rightPage))return; rightHeld=true; if(movie!=null)togglePause(); else if(page.equals("archive")&&tab==0&&!recordings.isEmpty()){Show item=recordings.get(archiveIndex);playRecording(item,resume(item));} else requestReplay(); }
    SharedPreferences prefs;
    final Handler ui=new Handler(Looper.getMainLooper());
    private static ThreadPoolExecutor workers(int size){
        ThreadPoolExecutor executor=(ThreadPoolExecutor)Executors.newFixedThreadPool(size);
        executor.setKeepAliveTime(30,TimeUnit.SECONDS);
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }
    final ThreadPoolExecutor pool=workers(3);
    Server server;
    JSONObject saved;
    String profile="",page="loading",message="";
    int channel,engine,formId,numberMode; volatile int epoch;
    boolean active,held;
    String pressPage="";
    long start;
    ExoPlayer exo;
    LibVLC lib;
    MediaPlayer vlc;
    ScrollView scroll;
    LinearLayout body,cycleRows;
    private static boolean menuTarget(View row){
        return row!=null && row.getVisibility()==View.VISIBLE && row.isEnabled() && row.isFocusable();
    }
    private boolean cycleMenu(int key,boolean down){
        LinearLayout rows=cycleRows;
        if(rows==null || (key!=KeyEvent.KEYCODE_DPAD_UP && key!=KeyEvent.KEYCODE_DPAD_DOWN))return false;
        int direction=key==KeyEvent.KEYCODE_DPAD_UP?-1:1;
        View current=rows.getFocusedChild();
        if(current!=null && (!current.isFocused() || current instanceof EditText))return false;
        int index=MenuCycle.next(rows.getChildCount(),rows.indexOfChild(current),direction,
            i->menuTarget(rows.getChildAt(i)));
        if(index<0)return false;
        if(down){
            View target=rows.getChildAt(index);
            if(target==current)return false; // allow scrolling text in a one-action panel
            if(!target.requestFocus())return false;
            if(target.isLaidOut()){
                Rect visible=new Rect();
                target.getDrawingRect(visible);
                target.requestRectangleOnScreen(visible,true);
            }
        }
        return true;
    }
    TextView state;
    // TV-Zustand und Theme
    Logos logos;
    final ThreadPoolExecutor playerPool=workers(2);
    Nav nav;
    int light,muted,accent;
    boolean day;
    int serial,holdKey,gridIndex,tab,archiveIndex,epgIndex;
    int retries;
    boolean ticketDenied;
    String digits="";
    Show movie;
    long resumeMs;
    boolean ended;
    long lastKey;
    ScrollView reading;
    Runnable previous,scheduleReturn,archiveReturn;
    java.util.List<Show> scheduleList=new ArrayList<>(),recordings=new ArrayList<>();
    int scheduleChannel;
    boolean working,refreshing;
    private NetJob refreshJob;
    private void cancelRefresh(){
        ui.removeCallbacks(refreshTick);
        if(refreshJob!=null){refreshJob.cancel();refreshJob=null;}
        refreshing=false;refreshLimit=0;
    }
    int n(String key,int fallback){return prefs.getInt(key,fallback);}
    boolean flag(String key){return n(key,0)!=0;}
    void save(String k,int x){prefs.edit().putInt(k,x).apply();}
    private float layoutScale=1f;
    private void updateLayoutScale(){
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        layoutScale=Math.min(dm.widthPixels/1104f,dm.heightPixels/621f);
    }
    int u(int a){return Math.round(a*layoutScale);}
    void colors(){
        day=n("theme",0)==1||(n("theme",0)==2&&(getResources().getConfiguration().uiMode&48)==16);
        light=RowTone.text(day);muted=RowTone.secondary(day);
        accent=RowTone.accent(day);
    }
    int transparency(){return Overlay.transparency(n("transparency",-1),flag("solid"));}
    PanelPaint glass(){return PanelPaint.panel(day,Overlay.alpha(transparency(),false),u(RowTone.PANEL_RADIUS));}
    int badgeColor(){
        return (Overlay.alpha(transparency(),true)<<24)|(day?0x00eaf2fe:0x00122235);
    }
    PanelPaint badgeSurface(){
        int a=Overlay.alpha(transparency(),true)<<24;
        return day?grad(a|0x00f8fcff,a|0x00d6e7f7,20):grad(a|0x00253c57,a|0x00142438,20);
    }
    TextView badge(String text,int size){
        TextView t=txt(text,size,light,true);
        t.setGravity(Gravity.CENTER);t.setPadding(u(13),0,u(13),0);
        t.setBackground(badgeSurface());return t;
    }
    float scaled(float a){return a*layoutScale;}
    PanelPaint rowPaint(int state){
        if(state==RowTone.PLAIN)return null;
        PanelPaint fill=new PanelPaint(u(RowTone.RADIUS),RowTone.color(day,state));
        if(state==RowTone.FOCUS)fill.border(Math.max(1f,scaled(1.1f)),RowTone.edge(day));
        return fill;
    }
    // Focus has priority over the saved value. Moving away restores its shade.
    private void trackRow(View v,boolean current,int idle){
        v.setDefaultFocusHighlightEnabled(false);
        v.setActivated(current);
        v.setBackground(rowPaint(RowTone.state(v.hasFocus(),current,idle)));
        v.setOnFocusChangeListener((row,on)->row.setBackground(
            rowPaint(RowTone.state(on,row.isActivated(),idle))));
    }
    PanelPaint insetSurface(){return new PanelPaint(u(17),day?0x100b488a:0x48020c1b);}
    void panelSurface(View v){
        v.setBackground(glass());v.setElevation(u(9));
    }
    TextView txt(String text,int size,int color,boolean bold){
        TextView t=label(text,16,color,bold);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u(size));
        if(bold&&size>=22)t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(u(5),u(2),u(5),u(2));t.setIncludeFontPadding(false);
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    LinearLayout group(boolean horizontal){
        LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void stretch(LinearLayout parent,View v){
        boolean row=parent.getOrientation()==LinearLayout.HORIZONTAL;
        parent.addView(v,new LinearLayout.LayoutParams(row?0:-1,row?-2:0,1));
    }
    void appear(View v){
        if(flag("still"))return;
        v.setAlpha(.15f);v.setTranslationY(u(8));
        v.animate().alpha(1).translationY(0).setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f)).setDuration(230).start();
    }
    private TextView transientNote;
    private final Runnable removeNote=this::clearNote;
    private void clearNote(){
        ui.removeCallbacks(removeNote);
        if(transientNote==null)return;
        transientNote.animate().cancel();
        root.removeView(transientNote);
        transientNote=null;
    }
    void note(String msg){
        if(!active||isFinishing()||isDestroyed())return;
        clearNote();
        TextView t=label(msg,17,light,true);
        t.setFocusable(false);t.setMaxWidth(u(820));t.setGravity(Gravity.CENTER);
        t.setPadding(u(20),u(10),u(20),u(10));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        t.setBackground(PanelPaint.panel(day,250,u(12)));t.setElevation(u(12));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        lp.topMargin=u(38);transientNote=t;root.addView(t,lp);appear(t);
        ui.postDelayed(removeNote,3000);
    }
    NetJob ticketJob,replayJob,guideJob;
    void cancelGuide(){
        if(guideJob!=null){guideJob.cancel();guideJob=null;}
    }
    private final Overlay.Fade fade=new Overlay.Fade();
    private void cancelFade(){
        Runnable completion=fade.cancel();
        if(completion==null)return;
        ui.removeCallbacks(completion);
        layer.animate().withEndAction(null).setListener(null).cancel();
        layer.setAlpha(1f);
    }
    private void resumePanel(){
        if(!fade.active())return;
        cancelFade();
        updateReplayControls();
    }
    private final PanelIdle panelIdle=new PanelIdle();
    private final Runnable panelExpiry=this::expirePanel;
    private void startPanelIdle(long origin){
        String key=PanelIdle.key(page);
        if(key==null||prefs==null||server==null)return;
        panelIdle.open(n(key,PanelIdle.DEFAULT),origin);
        schedulePanelExpiry();
    }
    private void schedulePanelExpiry(){
        ui.removeCallbacks(panelExpiry);
        if(panelIdle.enabled()&&active&&hasWindowFocus()&&smartPopup==null)
            ui.postAtTime(panelExpiry,panelIdle.deadline());
    }
    private void interactWithPanel(){
        if(!panelIdle.enabled())return;
        if(fade.active()&&smartPopup==null)resumePanel();
        panelIdle.interact(SystemClock.uptimeMillis());
        schedulePanelExpiry();
    }
    private void expirePanel(){
        if(!active||!hasWindowFocus()||smartPopup!=null||server==null||holdKey!=0||
           !panelIdle.enabled()||PanelIdle.key(page)==null||fade.active())return;
        if(!panelIdle.expired(SystemClock.uptimeMillis())){schedulePanelExpiry();return;}
        if(page.equals("grid")||page.equals("gridDrop")){
            stopRows();gridCache.clear();
        }
        // The external player owns the screen on some Zidoo devices.
        // Fall back to the station list if no in-app picture is available.
        if(useNativePlayer||(exo==null&&vlc==null&&!loading())){channels();return;}
        fadeOut();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        interactWithPanel();
        return super.dispatchTouchEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_SCROLL)interactWithPanel();
        return super.dispatchGenericMotionEvent(event);
    }
    boolean manualRead;
    final ArrayList<TextView> eventActions=new ArrayList<>();
    void clear(){
        if(panelIdle.enabled()){ui.removeCallbacks(panelExpiry);panelIdle.clear();}
        if(page.equals("audioSync"))endSync();
        if(page.equals("phone")){formId++;closePhone();}
        liveBar=null;audioHint=null;audioMenuItem=null;java.util.Arrays.fill(gridButtons,null);
        if(guideRows!=null)guideRows.stopReading();
        guideRows=null;cancelGridRedraw();
        ui.removeCallbacks(autoRead);manualRead=false;eventActions.clear();
        cancelFade();
        cancelGuide();
        replayHint=closeHint=null;programReplay=null;replaySelected=false;serial++;ui.removeCallbacks(hide);ui.removeCallbacks(dialFinish);ui.removeCallbacks(transportTick);
        buttons=null;positionText=remainingText=loadingText=null;played=null;
        digits="";
        for(int i=0;i<layer.getChildCount();i++){
            View child=layer.getChildAt(i);
            child.animate().withEndAction(null).setListener(null).cancel();
            child.clearAnimation();
        }
        boolean protectedPanel="phone".equals(page)||"setup".equals(page);
        layer.removeAllViews();layer.setBackground(null);page="live";reading=null;
        if(protectedPanel)getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        // A new page may be built immediately. Repaint the full parent including
        // old shadow bounds, without detaching the video surface or the camera.
        root.invalidate();
        root.postInvalidateOnAnimation();
        summary=null;stationBoard=null;summaryHeader=null;progressSlot=null;
        body=cycleRows=null;scroll=null;state=null;hintEvent=null;legends=playbackHints=null;
        channelHeading=showHeading=showTiming=description=elapsed=remaining=null;
    }
    void fadeOut(){
        if(useNativePlayer&&server!=null){menu();return;}
        if(fade.active())return;
        ui.removeCallbacks(hide);
        if(flag("still")){clear();return;}
        int duration=n("fade",600);
        Runnable finish=fade.begin(this::clear);
        ui.postDelayed(finish,duration+150L);
        layer.animate().alpha(0).setDuration(duration).withEndAction(finish).start();
    }
    final Runnable hide=()->{if(!useNativePlayer&&(page.equals("info")||page.equals("channels")||page.equals("groups")||page.equals("transport")))fadeOut();};
    final Runnable dialFinish=()->finishDial();
    final Runnable longPress=this::handleLongPress;
    private void handleLongPress(){
        if(!active||holdKey==0||!page.equals(pressPage))return;
        held=true;
        if(movie!=null){movieOK();return;}
        if(page.equals("archive"))toggleArchiveReading();
        else if(page.equals("channels"))openSchedule(nav.focus,this::drawList);
        else if(page.equals("grid")){if(gridTool!=GuideBar.GRID)openGridTool();else openSchedule(nav.list().ids.get(gridIndex),this::drawGrid);}
        else if(page.equals("info")){
            nav.open(channel);
            openSchedule(channel,this::info);
        }
        else if(video())channels();
    }
    void digitInput(int key){
        boolean opening=digits.isEmpty();
        String keep=digits;
        if(key==-2){if(keep.isEmpty()||keep.contains("."))return;keep+=".";}
        else if(key==-3){if(keep.length()<2){if(useNativePlayer)channels();else clear();return;}keep=keep.substring(0,keep.length()-1);}
        else keep+=key;
        if(keep.length()>12)return;
        clear();page="digits";digits=keep;Dial.Match m=match();
        LinearLayout b=group(false);panelSurface(b);b.setPadding(u(19),u(12),u(19),u(12));
        LinearLayout row=group(true);
        if(m.exact>=0)row.addView(logo(m.exact,current(m.exact)),u(70),u(50));
        LinearLayout text=group(false);text.setPadding(u(10),0,0,0);
        text.addView(txt(digits,31,light,true));
        text.addView(txt(m.exact>=0?server.stations.get(m.exact).name:m.longer?Words.text(R.string.ui_more_digits_1):Words.text(R.string.ui_no_matching_number_2),18,muted,false));
        stretch(row,text);b.addView(row,-1,u(66));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(u(392),-2,Gravity.TOP|Gravity.END);lp.topMargin=u(32);lp.setMarginEnd(u(40));
        layer.addView(b,lp);
        if(opening)appear(b);
        ui.postDelayed(dialFinish,m.exact>=0&&!m.longer?280:n("digitWait",1600));
    }
    Dial.Match match(){
        String target=Dial.normalized(digits);
        if(numberMode==1)return Dial.numbered(target,server.stations.size());
        Dial.Match m=new Dial.Match();
        Nav.Group group=nav.groups.get(nav.active);
        for(int i=server.stations.size()-1;i>=0;i--){
            String code=server.stations.get(i).dialCode;
            if(code.startsWith(target))m.offer(target,code,i,code.equals(target)&&group.position(i)>=0);
        }
        return m;
    }
    void finishDial(){
        if(!page.equals("digits"))return;
        int idx=match().exact;
        if(idx<0){note(Words.text(R.string.ui_channel_3)+digits+Words.text(R.string.ui_is_not_assigned_4));if(useNativePlayer)channels();else clear();return;}
        nav.follow(idx);
        tune(idx);
    }
    private java.text.DateFormat timeFmt,dayFmt,dateFmt;
    String tm(long sec){return timeFmt.format(new java.util.Date(sec*1000));}
    String date(long sec){return dayFmt.format(new java.util.Date(sec*1000));}
    String span(Show s){return tm(s.start)+" – "+tm(s.stop)+"    ·    "+s.duration()+Words.text(R.string.ui_min_5);}
    Show show(int id,int column){
        java.util.List<Show> list=server.guide.get(server.stations.get(id).id);
        if(list==null)return null;
        long now=Show.now();
        for(int i=0;i<list.size();i++){
            Show s=list.get(i);
            if(s.stop>now&&column--==0)return s;
        }
        return null;
    }
    Show current(int id){Show s=show(id,0);return s!=null&&s.on()?s:null;}
    String title(Show s){return s==null?Words.text(R.string.ui_no_programme_information_6):s.title;}
    String mark(Show s){
        if(s==null)return "";
        Show t=server.timer(s);
        if(t!=null)return t.recording()?"●":t.scheduled()?"◷":"";
        return s.recording()?"●":s.scheduled()?"◷":"";
    }
    void status(LinearLayout p,Show s,boolean words,int color){
        String m=mark(s);if(m.isEmpty())return;
        boolean rec=m.equals("●");p.addView(txt(m+(words?(rec?Words.text(R.string.ui_recording_7):Words.text(R.string.ui_scheduled_8)):""),16,rec?0xffff414c:color,true));
    }
    Logos.Slot logoSlot(View owner,int index,Show s){
        Server.Station c=server.stations.get(index);
        return logos.bind(server,owner,c.name,flag("textLogos"),n("logoPlate",0),
            s==null?"":s.icon,c.icon,c.publicIcon,c.playlistLogo);
    }
    Logos.Icon logo(int index,Show s){
        Logos.Icon icon=new Logos.Icon(this,LogoTone.surface(day,false,false),light);
        icon.slot=logoSlot(icon,index,s);icon.setContentDescription(server.stations.get(index).name);return icon;
    }
    View progress(long a,long b,long now){
        FrameLayout bar=new FrameLayout(this);bar.setBackground(grad(day?0x38000000:0x40ffffff,day?0x38000000:0x40ffffff,2));
        int fraction=Nav.progress(a,b,now);
        View f=new View(this);f.setBackground(grad(light,accent,2));
        if(fraction>0){
            android.graphics.drawable.ClipDrawable clip=new android.graphics.drawable.ClipDrawable(f.getBackground(),Gravity.START,android.graphics.drawable.ClipDrawable.HORIZONTAL);
            f.setBackground(clip);clip.setLevel(fraction*10);bar.addView(f);
        }
        return bar;
    }
    void timeBar(LinearLayout p,Show s){
        if(s==null)return;
        long now=Show.now();

        LinearLayout l=group(true);
        stretch(l,txt(Words.format(R.string.minutes_elapsed,Math.max(0,(now-s.start)/60)),16,muted,true));
        l.addView(txt(Words.format(R.string.minutes_left,Math.max(0,(s.stop-now+59)/60)),16,muted,true));p.addView(l,-1,u(30));
        p.addView(progress(s.start,s.stop,now),-1,u(4));
    }
    TextView prose(String desc,int size){
        TextView t=txt(desc.isEmpty()?Words.text(R.string.ui_no_description_available_11):desc,size,light,false);
        t.setSingleLine(false);t.setEllipsize(null);t.setLineSpacing(0,1.14f);t.setGravity(Gravity.TOP|Gravity.START);return t;
    }
    // Fixed-height chrome. The now/next data can arrive in either order.
    static final class DetailCursor {
        java.util.List<Show> events=new ArrayList<>();
        int index,wanted;
        boolean loading;
    }
    DetailCursor details;
    String longDate(long seconds){
        return dateFmt.format(new java.util.Date(seconds*1000));
    }
    // Only the visible description reader is scrolled; never menus or lists.
    final Runnable autoRead=new Runnable(){
        @Override public void run(){
            ScrollView v=reading;
            if(!active||manualRead||!flag("autoRead")||v==null||!v.isAttachedToWindow()||!v.isShown()||fade.active())return;
            if(smartPopup!=null){ui.postDelayed(this,500);return;}
            if(v.getHeight()==0){ui.postDelayed(this,100);return;}
            if(!v.canScrollVertically(1))return;
            int speed=Math.max(0,Math.min(2,n("autoReadSpeed",1)));
            v.scrollBy(0,Math.max(1,u(1)));
            ui.postDelayed(this,speed==0?100:speed==1?50:25);
        }
    };
    void restartAutoRead(){
        ui.removeCallbacks(autoRead);
        if(active&&!manualRead&&flag("autoRead"))ui.postDelayed(autoRead,1000L*Math.max(1,Math.min(60,n("autoReadDelay",5))));
    }
    ScrollView reader(String text){
        ScrollView sv=new RemoteHint.Scroll(this);
        sv.setFocusable(false);sv.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        TextView v=prose(text,19);v.setPadding(u(5),u(6),u(22),u(7));sv.addView(v);
        restartAutoRead();
        return sv;
    }
    void readBy(int direction,boolean whole){
        if(reading==null)return;
        manualRead=true;ui.removeCallbacks(autoRead);
        int distance=whole?Math.max(u(38),reading.getHeight()-u(37)):u(60);
        reading.smoothScrollBy(0,direction*distance);
    }
    LinearLayout infobar(boolean more,boolean stats){
        LinearLayout b=group(false);panelSurface(b);b.setPadding(u(24),u(12),u(24),u(12));
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        Overlay o=new Overlay(dm.widthPixels,dm.heightPixels,more,stats);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(o.width,o.height,Gravity.TOP|Gravity.START);
        lp.setMarginStart(o.left);lp.topMargin=o.top;
        layer.addView(b,lp);return b;
    }
    void info(){info(false);}
    void info(boolean more){
        details=null;
        if(!more){renderBar();return;}
        DetailCursor cursor=new DetailCursor();details=cursor;
        Show first=current(channel),next=show(channel,first==null?0:1);
        if(first!=null)cursor.events.add(first);
        if(next!=null)cursor.events.add(next);
        cursor.loading=true;renderDetail();
        Server src=server;String key=src.stations.get(channel).id;int days=n("days",7);
        NetJob job=new NetJob();guideJob=job;
        pool.execute(()->{
            try{
                java.util.List<Show> loaded=src.schedule(key,days,job);
                ui.post(()->{
                    if(job!=guideJob||details!=cursor||!page.equals("detail")||server!=src||isDestroyed())return;
                    guideJob=null;
                    cursor.loading=false;
                    Show selected=cursor.events.isEmpty()?null:cursor.events.get(cursor.index);
                    int old=cursor.index;
                    if(!loaded.isEmpty()){
                        cursor.events=loaded;cursor.index=0;
                        if(selected!=null)for(int i=0;i<loaded.size();i++)if(loaded.get(i).same(selected)){cursor.index=i;break;}
                    }
                    boolean redraw=selected==null||cursor.events.isEmpty()||!cursor.events.get(cursor.index).same(selected);
                    if(cursor.wanted>old){
                        int target=Math.min(cursor.events.size()-1,cursor.index+cursor.wanted-old);
                        if(target>cursor.index){cursor.index=target;redraw=true;}
                        else if(!fade.active())note(Words.text(R.string.ui_no_further_programme_available_12));
                    }
                    cursor.wanted=cursor.index;
                    if(redraw&&!fade.active())renderDetail();
                });
            }catch(Exception e){
                ui.post(()->{if(guideJob==job&&details==cursor&&page.equals("detail")&&!isDestroyed()){
                    guideJob=null;cursor.loading=false;if(!fade.active()&&cursor.wanted>cursor.index)note(error(e));cursor.wanted=cursor.index;
                }});
            }
        });
    }
    void browseDetail(int delta){
        if(details==null)return;
        int next=details.index+delta;
        if(next<0){details.wanted=details.index;return;}
        if(next>=details.events.size()){
            if(details.loading)details.wanted=next;else note(Words.text(R.string.ui_no_further_programme_available_12));return;
        }
        details.index=details.wanted=next;renderDetail();
    }
    final ThreadPoolExecutor replayPool=workers(1);
    private final ReplaySearch replaySearch=new ReplaySearch();
    Future<?> lookup;
    final Runnable replayCheck=this::checkOffer;
    Replay offer,online;
    Show checked,requestedReplay;
    TextView checkingNotice;
    long nextLookup,windowOffset;
    int replayMisses;
    int checkedPolicy;
    RemoteHint replayHint,closeHint;
    Show hintEvent;
    private TextView programReplay;
    private final Runnable replayBoundary=this::nextBroadcast;
    private void nextBroadcast(){
        if(!active||movie!=null||server==null)return;
        if(!offered()){offer=null;updateReplayControls();}
        if(!loading()&&(video()||programReplay!=null)){
            if(page.equals("info")&&!fade.active()&&holdKey==0&&liveBar!=null&&liveBar.needsUpdate())redrawInfo();
            checkOffer();
            if(current(channel)==null&&!refreshing)refreshData();
        }
    }
    void cancelReplayLookup(){
        ui.removeCallbacks(replayCheck);
        if(replayJob!=null){replayJob.cancel();replayJob=null;}
        if(lookup!=null){lookup.cancel(true);lookup=null;replayPool.purge();}
    }
    void resetOffer(){
        cancelReplayLookup();
        ui.removeCallbacks(replayBoundary);
        finishReplayRequest(false);
        checked=null;offer=null;nextLookup=0;replayMisses=0;
        updateReplayControls();
    }
    boolean offered(){
        return offer!=null&&movie==null&&server!=null&&offer.show.on()&&
            sameSearch(offer.show,current(channel))&&checkedPolicy==n("restart",0);
    }
    void updateReplayControls(){
        boolean valid=offered();
        if(fade.active())return;
        if(replayHint!=null){
            boolean ready=valid&&offer.show.sameBroadcast(hintEvent)&&hintEvent.on();
            boolean pending=!valid&&lookup!=null&&replayMisses==0&&checked!=null
                &&checked.sameBroadcast(hintEvent)&&checked.on()&&checked.sameBroadcast(current(channel));
            boolean visible=Overlay.showReplayHint(page,false,ready||pending);
            if(!visible||!ready)selectReplay(false);
            if(visible&&ready)replayHint.restart(offer.action(),replaySelected);
            else if(visible)replayHint.searching(Words.text(checkedPolicy==1?R.string.ui_start_over_18:R.string.ui_catch_up_413)+" …");
            replayHint.setClickable(ready);
            replayHint.setVisibility(visible?View.VISIBLE:View.GONE);
        }
        if(programReplay!=null){
            if(valid)programReplay.setText(offer.action());
            programReplay.setVisibility(valid?View.VISIBLE:View.GONE);
        }
    }
    void checkOffer(){
        int policy=n("restart",0);
        if(!active||movie!=null||server==null||policy==0){resetOffer();return;}
        Show event=current(channel);
        if(event==null){resetOffer();liveMark("search_no_epg");return;}
        long now=SystemClock.elapsedRealtime();
        if(loading()||(!useNativePlayer&&stableSince==0))return;
        long remaining=Zap.BACKGROUND_MS-(now-stableSince);
        if(!useNativePlayer&&remaining>0){
            ui.removeCallbacks(replayCheck);
            ui.postDelayed(replayCheck,remaining);
            return;
        }
        boolean same=sameSearch(event,checked)&&checkedPolicy==policy;
        if(same&&(lookup!=null||now<nextLookup&&event.description.equals(checked.description)))return;
        if(!same){
            replayMisses=0;
            if(!sameSearch(event,requestedReplay))finishReplayRequest(false);
        }
        cancelReplayLookup();
        ui.removeCallbacks(replayBoundary);
        if(!same||!offered()){offer=null;updateReplayControls();}
        checked=event;checkedPolicy=policy;
        ui.postDelayed(replayBoundary,Math.max(1,event.stop*1000L-System.currentTimeMillis()+100));
        Server.Station station=server.stations.get(channel);
        int stamp=epoch,index=channel;
        NetJob job=new NetJob();replayJob=job;
        lookup=replayPool.submit(()->{
            ReplaySearch.Result fetched;
            try{fetched=replaySearch.find(job,event,station,policy);}
            catch(RuntimeException malformed){fetched=new ReplaySearch.Result(null,true,false,"internal");}
            final ReplaySearch.Result answer=fetched;
            ui.post(()->{
                if(!active||epoch!=stamp||channel!=index||replayJob!=job||checked!=event||
                   checkedPolicy!=policy||policy!=n("restart",0))return;
                replayJob=null;lookup=null;
                Show currentEvent=current(index);
                if(movie!=null||!event.on()||!sameSearch(event,currentEvent)){
                    resetOffer();checkOffer();return;
                }
                liveMark("search_"+answer.report);
                Replay result=answer.hit;
                Replay candidate=useNativePlayer&&result!=null&&result.window?null:result;
                boolean first=!offered()||offer.window&&candidate!=null&&!candidate.window;
                boolean keep=answer.temporary&&!answer.denied&&ReplayRules.keepOffer(same,offered(),offer!=null&&offer.window,
                        candidate==null,candidate!=null&&candidate.window,replayMisses);
                if(!keep)offer=candidate;
                if(requestedReplay!=null)finishReplayRequest(offer==null&&sameSearch(event,requestedReplay));
                boolean retryVod=candidate==null||(policy==2&&candidate.window);
                if(retryVod)replayMisses++;else replayMisses=0;
                long delay=ReplayRules.retryMs(replayMisses);
                if(answer.temporary&&replayMisses==1)delay=10000;
                nextLookup=SystemClock.elapsedRealtime()+delay;
                updateReplayControls();
                long delivered=SystemClock.elapsedRealtime();
                if(first&&offered()&&page.equals("info")&&!fade.active()&&holdKey==0&&infoUntil>delivered
                        &&infoUntil-delivered<2500&&offer.show.sameBroadcast(hintEvent)){
                    infoUntil=delivered+2500;ui.removeCallbacks(hide);ui.postDelayed(hide,2500);
                }
                ui.removeCallbacks(replayCheck);
                if(retryVod){
                    if(!event.description.equals(currentEvent.description))delay=1;
                    ui.postDelayed(replayCheck,delay);
                }
            });
        });
        updateReplayControls();
    }
    private static boolean sameSearch(Show a,Show b){
        return a!=null&&a.sameBroadcast(b)&&a.stop==b.stop&&a.title.equals(b.title)
            &&a.subtitle.equals(b.subtitle)&&a.replayUrl.equals(b.replayUrl)&&a.episodeUri.equals(b.episodeUri);
    }
    private void finishReplayRequest(boolean unavailable){
        if(checkingNotice!=null&&checkingNotice==transientNote)clearNote();
        checkingNotice=null;
        if(unavailable&&!fade.active()&&(page.equals("info")||page.equals("detail"))
                &&requestedReplay!=null&&requestedReplay.sameBroadcast(hintEvent))
            note(Words.text(R.string.ui_start_over_is_unavailable_for_this_p_352));
        requestedReplay=null;
    }
    void requestReplay(){
        if(canReplay()||(page.equals("live")&&offered())){startOffer();return;}
        if(!video()||movie!=null){note(Words.text(R.string.ui_restart_unavailable_0));return;}
        if(n("restart",0)==0){note(Words.text(R.string.ui_enable_in_settings_guide_catch_up_350));return;}
        Show event=current(channel);
        if(event==null){
            note(Words.text(R.string.ui_no_programme_information_6));
            if(!refreshing)refreshData();
            return;
        }
        if(page.equals("detail")&&displayedEvent!=null&&!displayedEvent.sameBroadcast(event)){
            note(Words.text(R.string.ui_start_over_is_only_available_for_the_349));return;
        }
        requestedReplay=event;
        if(lookup==null&&!loading()){
            nextLookup=0;replayMisses=0;checkOffer();
        }
        if(page.equals("live"))info();
        else if(page.equals("info"))armInfo();
        note(Words.text(R.string.ui_still_checking_availability_351));
        checkingNotice=transientNote;
    }
    void startOffer(){
        if(!offered()){note(Words.text(R.string.ui_programme_start_no_longer_available_13));return;}
        Replay selection=offer;
        stopPlayback();online=selection;movie=selection.show;resumeMs=0;pausedByUser=false;ended=false;
        startOnline();
    }
    void startOnline(){
        if(useNativePlayer){nativeLoading();nativeLaunch(epoch,online.url);return;}
        int seq=epoch;windowOffset=0;start=SystemClock.elapsedRealtime();
        pendingStream=true;message=Words.text(R.string.ui_loading_14)+online.source()+" …";transport();
        startTimeout=()->{if(seq==epoch&&loading())failure(seq,Words.text(R.string.ui_online_stream_unavailable_15));};
        ui.postDelayed(startTimeout,18000);
        startPlayer(seq,Uri.parse(online.url),false);
    }
    RemoteHint hint(Key key,String label) {
        return new RemoteHint(this,key,label);
    }

    // A window and its legends are siblings. Only the window paints the large surface.
    LinearLayout outside(View panel,int width,int height,int gravity,int inset){
        return outside(panel,width,height,gravity,inset,u(Overlay.MARGIN));
    }
    LinearLayout outside(View panel,int width,int height,int gravity,int inset,int top){
        LinearLayout stack=group(false);
        stack.setGravity(Gravity.TOP);
        stack.setClipChildren(false);
        FrameLayout.LayoutParams place=new FrameLayout.LayoutParams(width,-2,gravity);
        place.topMargin=top;place.bottomMargin=u(Overlay.MARGIN);
        if((gravity&Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK)==Gravity.END)place.setMarginEnd(inset);
        else if((gravity&Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK)==Gravity.START)place.setMarginStart(inset);
        layer.addView(stack,place);
        // The panel may shrink for the keyboard. The hint row keeps its own space.
        stack.addView(panel,new LinearLayout.LayoutParams(-1,height,1));
        LinearLayout footer=group(true);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams foot=new LinearLayout.LayoutParams(-1,u(Overlay.PILL));
        foot.topMargin=u(Overlay.GAP);
        stack.addView(footer,foot);
        return footer;
    }
    void addHeader(LinearLayout panel,View head){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(Overlay.HEADING));
        lp.bottomMargin=u(Overlay.HEADER_GAP);
        panel.addView(head,0,lp);
    }
    void gap(LinearLayout row){row.addView(new Space(this),u(10),1);}
    void addClock(Overlay o){
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(u(76),o.pill,Gravity.TOP|Gravity.START);
        corner.topMargin=o.clockTop;corner.setMarginStart(o.left+o.width-corner.width);
        layer.addView(new ClockBadge(this),corner);
    }
    LinearLayout lowerRow(Overlay o){
        LinearLayout row=group(true);
        FrameLayout.LayoutParams foot=new FrameLayout.LayoutParams(o.width,o.pill,Gravity.TOP|Gravity.START);
        foot.setMarginStart(o.left);foot.topMargin=o.below;layer.addView(row,foot);
        return row;
    }
    void appearInfo(){
        for(int i=0;i<layer.getChildCount();i++){
            View child=layer.getChildAt(i);
            if(!(child instanceof ClockBadge))appear(child);
        }
    }

    void space(LinearLayout row) {
        stretch(row,new Space(this));
    }

    boolean replaySelected;
    boolean canReplay(){
        return Overlay.canStart(page,offered(),replayHint!=null && hintEvent!=null && hintEvent.on()
            && hintEvent.sameBroadcast(current(channel)) && replayHint.getVisibility()==View.VISIBLE);
    }
    void selectReplay(boolean select){
        replaySelected=select;
        if(replayHint!=null){
            replayHint.setSelected(select);
            if(offered())replayHint.restart(offer.action(),select);
        }
        if(closeHint!=null)closeHint.setVisibility(select?View.GONE:View.VISIBLE);
    }
    RemoteHint capsule(Overlay o,Key key,String text){
        return new RemoteHint(this,key,text,o.pill);
    }
    private RemoteHint audioHint;
    private TextView audioMenuItem;
    private boolean multiAudio;
    private void addAudioHint(LinearLayout row,Overlay o){
        // Recheck on opening as some inputs publish tracks late.
        updateAudioChoice();
        audioHint=capsule(o,Key.AUDIO,"Audio");
        audioHint.setOnClickListener(v->audioMenu());
        audioHint.setFocusable(false);
        audioHint.setVisibility(multiAudio?View.VISIBLE:View.GONE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,o.pill);
        lp.setMarginStart(u(12));
        row.addView(audioHint,lp);
    }
    private void showAudioChoice(boolean value){
        multiAudio=value;
        int visibility=value?View.VISIBLE:View.GONE;
        if(audioHint!=null)audioHint.setVisibility(visibility);
        if(audioMenuItem!=null)audioMenuItem.setVisibility(visibility);
        if(buttons!=null&&buttons.length>5){
            buttons[5].setVisibility(visibility);
            if(!value&&control==5){control=4;paintControls();}
        }
    }
    private void updateAudioChoice(){
        if(!active||loading()||stableSince==0)return;
        try{
            AudioSet tracks=AudioChoices.count(exo,vlc);
            int total=tracks.total(),supported=exo!=null?tracks.playable():total;
            if(total!=reportedTracks||supported!=reportedSupported){
                liveMark("audio_"+total+"_selectable_"+supported);
                reportedTracks=total;reportedSupported=supported;
            }
            showAudioChoice(tracks.multiple());
            if(!tracks.multiple()&&page.equals("audio"))closeAudio(true);
        }catch(RuntimeException ignored){liveMark("audio_pending");}
    }
    private int reportedTracks=-1,reportedSupported=-1,soundPass;
    private final Runnable refreshSound=this::updateAudioChoice;
    // Some PMTs and player track lists settle after the initial frame.
    private final Runnable settleSound=new Runnable(){
        public void run(){
            if(!active||loading()||stableSince==0)return;
            ui.removeCallbacks(refreshSound);updateAudioChoice();
            if(++soundPass<4)ui.postDelayed(this,soundPass==1?350:soundPass==2?900:1800);
        }
    };
    private void audioEvent(int seq){
        if(seq!=epoch||!active||loading())return;
        checkDelaySoon();
        // Coalesce bursts of ESAdded / ESDeleted when a new PMT arrives.
        ui.removeCallbacks(refreshSound);
        ui.postDelayed(refreshSound,80);
    }
    void detailHints(boolean stats,Show event){
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        Overlay o=new Overlay(dm.widthPixels,dm.heightPixels,true,stats);
        addClock(o);
        LinearLayout row=lowerRow(o);
        row.addView(capsule(o,Key.LEFT,Words.text(R.string.ui_previous_programme_16)));space(row);
        closeHint=capsule(o,Key.OK,Words.text(R.string.ui_close_17));row.addView(closeHint);
        if(event==null||event.sameBroadcast(current(channel)))addAudioHint(row,o);
        if(event!=null && event.on() && event.sameBroadcast(current(channel)) && n("restart",0)>0){
            hintEvent=event;
            replayHint=capsule(o,Key.PLAY,Words.text(R.string.ui_start_over_18));
            updateReplayControls();
            replayHint.setOnClickListener(v->{if(canReplay())startOffer();});
            replayHint.setFocusable(false);
            LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(-2,o.pill);
            action.setMarginStart(u(12));
            row.addView(replayHint,action);
            if(!loading())checkOffer();
        }
        space(row);
        row.addView(capsule(o,Key.RIGHT,Words.text(R.string.ui_next_programme_19)).arrowAtEnd());
    }

    // Keep a single set of views while zapping. clear() drops the references
    // when the user leaves this page, so a theme or layout change starts fresh.
    private LiveBar liveBar;
    private final class LiveBar {
        final Logos.Icon logoView=new Logos.Icon(MainActivity.this,LogoTone.surface(day,false,false),light);
        final TextView name=txt("",27,light,true),meta=txt("",18,muted,true);
        final TextView currentMark=txt("",16,light,true),nextMark=txt("",16,light,true);
        final TextView nextTime=txt("",17,muted,true),nextTitle=txt("",18,light,true),length=txt("",16,muted,false);
        final TextView spent=txt("",16,muted,true),left=txt("",16,muted,true);
        final TextView missing=txt(Words.text(R.string.ui_programme_information_unavailable_24),16,muted,false);
        final LinearLayout timeRow=group(true);
        final FrameLayout track=new FrameLayout(MainActivity.this);
        final android.graphics.drawable.ClipDrawable fill=new android.graphics.drawable.ClipDrawable(
                grad(light,accent,2),Gravity.START,android.graphics.drawable.ClipDrawable.HORIZONTAL);
        final RemoteHint up,down;
        LiveBar(){
            boolean stats=flag("stats");
            LinearLayout b=infobar(false,stats);
            LinearLayout head=group(true);head.addView(logoView,u(76),u(52));
            LinearLayout titles=group(false);titles.setPadding(u(11),0,u(8),0);
            LinearLayout first=group(true);
            name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,scaled(Overlay.TITLE));
            name.setMaxWidth(u(735));first.addView(name);first.addView(currentMark);titles.addView(first);
            meta.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,scaled(Overlay.META));
            titles.addView(meta);stretch(head,titles);b.addView(head,-1,u(69));
            LinearLayout middle=group(false);
            stretch(timeRow,spent);timeRow.addView(left);middle.addView(timeRow,-1,u(30));
            track.setBackground(grad(day?0x38000000:0x40ffffff,day?0x38000000:0x40ffffff,2));
            View bar=new View(MainActivity.this);bar.setBackground(fill);track.addView(bar);
            middle.addView(track,-1,u(4));middle.addView(missing);b.addView(middle,-1,u(42));
            LinearLayout after=group(true);
            after.addView(txt(Words.text(R.string.ui_up_next_25),16,muted,false));
            after.addView(nextTime);stretch(after,nextTitle);after.addView(nextMark);after.addView(length);
            after.setBackground(grad(day?0x0c000000:0x0fffffff,day?0x08000000:0x09ffffff,RowTone.RADIUS));
            b.addView(after,-1,u(36));
            state=txt(message,14,muted,false);if(stats)b.addView(state,-1,u(21));
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
            Overlay o=new Overlay(dm.widthPixels,dm.heightPixels,false,stats);
            addClock(o);
            LinearLayout row=lowerRow(o);
            up=capsule(o,Key.UP,"");down=capsule(o,Key.DOWN,"");
            FrameLayout.LayoutParams top=new FrameLayout.LayoutParams(-2,o.pill,Gravity.TOP|Gravity.END);
            top.topMargin=o.above;top.setMarginEnd(dm.widthPixels-o.left-o.width);layer.addView(up,top);
            row.addView(capsule(o,Key.DETAILS,""));row.addView(new Space(MainActivity.this),u(12),1);
            row.addView(capsule(o,Key.HOLD,"EPG"));
            addAudioHint(row,o);
            if(n("restart",0)>0){
                replayHint=capsule(o,Key.PLAY,Words.text(R.string.ui_start_over_18));
                replayHint.setOnClickListener(v->{if(canReplay())startOffer();});
                replayHint.setFocusable(false);
                LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(-2,o.pill);
                action.setMarginStart(u(12));row.addView(replayHint,action);
            }
            space(row);row.addView(down);
        }
        private Show boundNext;
        private boolean boundLoading;
        boolean needsUpdate(){
            Show now=current(channel);
            return !Show.sameBar(displayedEvent,now)||!Show.sameBar(boundNext,show(channel,now==null?0:1))
                    ||(now==null||boundNext==null)&&boundLoading!=loading();
        }
        void updateTimers(){
            badgeFor(currentMark,displayedEvent);
            badgeFor(nextMark,boundNext);
        }
        void bindLogo(Show s){
            logoView.slot=logoSlot(logoView,channel,s);
            logoView.setContentDescription(server.stations.get(channel).name);
            logoView.invalidate();
        }
        void badgeFor(TextView view,Show s){
            String m=mark(s);
            int visibility=m.isEmpty()?View.GONE:View.VISIBLE;
            if(visibility==view.getVisibility()&&TextUtils.equals(m,view.getText()))return;
            view.setText(m);
            view.setTextColor("●".equals(m)?0xffff414c:light);
            view.setVisibility(visibility);
        }
        void bind(){
            Show s=current(channel),next=show(channel,s==null?0:1);
            displayedEvent=s;hintEvent=s;boundNext=next;boundLoading=loading();bindLogo(s);
            name.setText(s==null&&loading()?Words.text(R.string.ui_loading_channel_207):title(s));
            meta.setText(s==null?stationLabel(channel):s.subtitle.isEmpty()
                    ?Words.format(R.string.live_time,stationLabel(channel),tm(s.start),tm(s.stop))
                    :Words.format(R.string.live_subtitle,stationLabel(channel),tm(s.start),tm(s.stop),s.subtitle));
            updateTimers();
            timeRow.setVisibility(s==null?View.GONE:View.VISIBLE);
            track.setVisibility(timeRow.getVisibility());missing.setVisibility(s==null&&!loading()?View.VISIBLE:View.GONE);
            if(s!=null){
                long now=Show.now();
                spent.setText(Words.format(R.string.minutes_elapsed,Math.max(0,(now-s.start)/60)));
                left.setText(Words.format(R.string.minutes_left,Math.max(0,(s.stop-now+59)/60)));
                fill.setLevel(Nav.progress(s.start,s.stop,now)*10);
            }
            nextTime.setVisibility(next==null?View.GONE:View.VISIBLE);length.setVisibility(nextTime.getVisibility());
            nextTime.setText(next==null?"":tm(next.start)+Words.text(R.string.ui__23));
            nextTitle.setText(next!=null?next.title:loading()?"…":Words.text(R.string.ui_no_further_information_27));
            nextTitle.setTextColor(next==null?muted:light);
            length.setText(next==null?"":next.duration()+Words.text(R.string.ui_min_5));
            up.relabel(stationLabel(nav.neighbor(channel,1,flag("cross"))));
            down.relabel(stationLabel(nav.neighbor(channel,-1,flag("cross"))));
            state.setText(message);updateReplayControls();armInfo();
            if(s!=null&&replayHint!=null&&!loading()&&stableSince>0&&
                    SystemClock.elapsedRealtime()-stableSince>=Zap.BACKGROUND_MS)checkOffer();
        }
    }
    void renderBar(){
        boolean open=!page.equals("info")&&!page.equals("detail");
        if(liveBar==null||!page.equals("info")){
            clear();page="info";liveBar=new LiveBar();
        }else{
            // A new tune can arrive during the previous fade-out.
            cancelFade();
        }
        liveBar.bind();
        if(open)appearInfo();
    }

    Show displayedEvent;
    void renderDetail(){
        boolean open=!page.equals("info")&&!page.equals("detail");
        NetJob pending=page.equals("detail")?guideJob:null;
        if(pending!=null)guideJob=null;
        clear();guideJob=pending;page="detail";
        Show s=current(channel),next=show(channel,s==null?0:1);
        if(details!=null&&!details.events.isEmpty()){
            int i=details.index;s=details.events.get(i);
            next=i+1<details.events.size()?details.events.get(i+1):null;
        }
        displayedEvent=s;
        boolean future=s!=null&&s.start>Show.now();
        boolean stats=flag("stats");
        LinearLayout b=infobar(true,stats);
        LinearLayout head=group(true);head.addView(logo(channel,s),u(76),u(52));
        LinearLayout titleBox=group(false);titleBox.setPadding(u(11),0,u(8),0);
        LinearLayout titleLine=group(true);
        TextView mainTitle=txt(s==null&&loading()?Words.text(R.string.ui_loading_guide_20):title(s),27,light,true);
        mainTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,scaled(Overlay.TITLE));
        mainTitle.setMaxWidth(u(735));titleLine.addView(mainTitle);
        status(titleLine,s,false,light);
        titleBox.addView(titleLine);
        String timing=s==null?"":(future?date(s.start)+"    ":"")+tm(s.start)+" – "+tm(s.stop);
        String sub=s==null||s.subtitle.isEmpty()?"":"    ·    "+s.subtitle;
        TextView metadata=txt(stationLabel(channel)+(timing.isEmpty()?"":"    ·    "+timing)+sub,18,muted,true);
        metadata.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,scaled(Overlay.META));
        titleBox.addView(metadata);
        stretch(head,titleBox);b.addView(head,-1,u(69));
        reading=reader(s==null?"":s.description);
        b.addView(reading,-1,u(Playback.DETAIL));
        LinearLayout middle=group(false);
        if(s!=null&&!future)timeBar(middle,s);
        else if(future)middle.addView(txt(Words.text(R.string.ui_starts_on_21)+longDate(s.start)+Words.text(R.string.ui_at_22)+tm(s.start)+Words.text(R.string.ui__23),16,muted,false));
        else middle.addView(txt(Words.text(R.string.ui_programme_information_unavailable_24),16,muted,false));
        b.addView(middle,-1,u(42));
        LinearLayout after=group(true);after.addView(txt(Words.text(R.string.ui_up_next_25),16,muted,false));
        if(next!=null){
            after.addView(txt(tm(next.start)+Words.text(R.string.ui__23),17,muted,true));stretch(after,txt(next.title,18,light,true));
            status(after,next,false,light);after.addView(txt(next.duration()+Words.text(R.string.ui_min_5),16,muted,false));
        }else stretch(after,txt(loading()?"…":Words.text(R.string.ui_no_further_information_27),16,muted,false));
        after.setBackground(grad(day?0x0c000000:0x0fffffff,day?0x08000000:0x09ffffff,RowTone.RADIUS));
        b.addView(after,-1,u(36));
        detailHints(stats,s);
        state=txt(message,14,muted,false);if(stats)b.addView(state,-1,u(21));
        if(open)appearInfo();
        armInfo();
    }
    long infoUntil;
    void redrawInfo(){
        long stop=infoUntil;
        info();
        if(stop>0&&!loading()){
            infoUntil=stop;ui.removeCallbacks(hide);ui.postDelayed(hide,Math.max(1,stop-SystemClock.elapsedRealtime()));
        }
    }
    void armInfo(){
        ui.removeCallbacks(hide);
        infoUntil=0;
        if(page.equals("info")&&!loading()&&holdKey==0){
            long duration=n("seconds",5)*1000L;infoUntil=SystemClock.elapsedRealtime()+duration;
            ui.postDelayed(hide,duration);
        }
    }
    void channels(){nav.open(channel);page="";drawList();}
    long listUntil;
    void drawList(){showLists(false);}
    StationList stationBoard;
    LinearLayout summary;
    TextView channelHeading,showHeading,showTiming,description,elapsed,remaining;
    FrameLayout progressSlot;
    LinearLayout summaryHeader;
    private void startListTimer(){
        ui.removeCallbacks(hide);if(useNativePlayer)return;
        listUntil=SystemClock.elapsedRealtime()+n("listSec",15)*1000L;
        ui.postDelayed(hide,n("listSec",15)*1000L);
    }
    View wing(Key key,String label){
        if(label.isEmpty())return new Space(this);
        RemoteHint chip=hint(key,label).inHeader();
        return key==Key.RIGHT?chip.arrowAtEnd():chip;
    }
    LinearLayout bouquetHeader(int innerWidth,boolean neo,boolean choosing){
        String left="",right="";
        if(neo){
            left=nav.adjacentTitle(-1);
            right=nav.adjacentTitle(1);
        }else if(!choosing){
            if(nav.groups.size()>1)left=Words.text(R.string.group_short);
            right=Words.text(R.string.ui_close_17);
        }
        return listHeader(innerWidth,left,nav.list().title,right,neo?20:17);
    }
    LinearLayout listHeader(int innerWidth,String left,String centerText,String right,int size){
        // Widths depend only on the list viewport. Long names are ellipsized.
        int gapWidth=u(10);
        int flank=Overlay.sideWidth(innerWidth,gapWidth);
        int center=innerWidth-2*(flank+gapWidth);
        LinearLayout row=group(true);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.addView(wing(Key.LEFT,left),flank,u(Overlay.PILL));
        gap(row);
        TextView title=txt(centerText,size,light,true);
        title.setGravity(Gravity.CENTER);
        row.addView(title,center,-1);
        gap(row);
        row.addView(wing(Key.RIGHT,right),flank,u(Overlay.PILL));
        return row;
    }
    void showLists(boolean groups){
        boolean fresh=!(page.equals("channels")||page.equals("groups"));
        boolean enteringGroups=groups&&!page.equals("groups");
        clear();page=groups?"groups":"channels";
        boolean neo=!flag("side");
        Nav.Group group=nav.list();
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        Overlay layout=new Overlay(dm.widthPixels,dm.heightPixels,false,false);
        int width=neo?dm.widthPixels*94/100:u(582);
        LinearLayout window=group(false);panelSurface(window);
        int pad=u(Overlay.LIST_PAD);
        window.setPadding(u(16),pad,u(16),pad);
        int sideMargin=u(Overlay.MARGIN);
        int gravity=Gravity.TOP|(neo?Gravity.CENTER_HORIZONTAL:Gravity.END);
        LinearLayout footer=outside(window,width,layout.listHeight,gravity,neo?0:sideMargin,layout.listTop);
        addHeader(window,bouquetHeader(width-window.getPaddingLeft()-window.getPaddingRight(),neo,groups));
        LinearLayout row=group(true);stretch(window,row);
        if(!groups){
            footer.addView(hint(Key.OK,Words.text(R.string.ui_tune_in_28)));
            gap(footer);
            footer.addView(hint(Key.HOLD,"EPG"));
        }
        space(footer);
        if(!flag("hideCount")){
            footer.addView(badge(group.ids.size()+Words.text(R.string.ui_channels_29),15),-2,u(Overlay.PILL));
        }
        addClock(layout);
        stationBoard=new StationList(this,!neo,!groups);
        row.addView(stationBoard,new LinearLayout.LayoutParams(0,-1,neo?59:100));
        if(neo){attachSummary(row,false);updateSummary();}
        if(groups){
            LinearLayout g=group(false);panelSurface(g);g.setGravity(Gravity.TOP);
            g.setPadding(u(12),pad,u(12),pad);
            LinearLayout actions=outside(g,u(343),layout.listHeight,Gravity.END|Gravity.TOP,width+sideMargin+u(12),layout.listTop);
            LinearLayout heading=group(true);heading.setGravity(Gravity.CENTER);
            heading.addView(badge(Words.text(R.string.group_title),22),-2,-1);
            addHeader(g,heading);
            actions.addView(hint(Key.OK,Words.text(R.string.ui_select_bouquet_30)));space(actions);
            actions.addView(hint(Key.RIGHT,Words.text(R.string.ui_back_31)));
            int top=Nav.startRow(nav.picker,nav.groups.size(),10);
            LinearLayout slots=group(false);
            slots.setGravity(Gravity.TOP);stretch(g,slots);
            for(int i=top;i<top+10;i++){
                LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(-1,0,1);
                cell.setMargins(u(3),u(2),u(3),u(3));
                if(i>=nav.groups.size()){slots.addView(new Space(this),cell);continue;}
                Nav.Group q=nav.groups.get(i);boolean on=i==nav.picker;
                LinearLayout item=group(true);item.setPadding(u(7),0,u(8),0);
                stretch(item,txt(q.title,18,light,true));
                if(!flag("hideCount"))item.addView(txt(Integer.toString(q.ids.size()),16,muted,false));
                decorate(item,on,i==nav.view);slots.addView(item,cell);
            }
            if(enteringGroups)appear((View)g.getParent());
        }
        if(fresh&&!flag("still")){
            View stack=(View)window.getParent();
            stack.setAlpha(.15f);
            stack.animate().alpha(1).setDuration(230).start();
        }
        startListTimer();
    }
    void attachSummary(LinearLayout row,boolean archive){
        summary=group(false);summary.setGravity(Gravity.TOP);
        summary.setPadding(u(25),u(6),u(10),u(6));
        row.addView(summary,new LinearLayout.LayoutParams(0,-1,41));
        summaryHeader=group(true);
        channelHeading=txt("",17,muted,true);stretch(summaryHeader,channelHeading);
        summary.addView(summaryHeader,-1,u(47));
        showHeading=prose(" ",26);showHeading.setTypeface(Typeface.DEFAULT_BOLD);
        showHeading.setMaxLines(3);showHeading.setEllipsize(TextUtils.TruncateAt.END);
        summary.addView(showHeading);
        showTiming=txt("",17,muted,false);summary.addView(showTiming,-1,u(40));
        if(archive){
            reading=reader(" ");
            description=(TextView)reading.getChildAt(0);
            description.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u(18));
            stretch(summary,reading);
        }else{
            description=prose(" ",18);description.setLineSpacing(0,1.15f);
            description.setEllipsize(TextUtils.TruncateAt.END);
            description.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                TextView text=(TextView)v;
                int lines=Math.max(1,(b-t-text.getPaddingTop()-text.getPaddingBottom())/Math.max(1,text.getLineHeight()));
                if(text.getMaxLines()!=lines)text.setMaxLines(lines);
            });
            stretch(summary,description);
        }
        progressSlot=new FrameLayout(this);
        LinearLayout.LayoutParams meter=new LinearLayout.LayoutParams(-1,u(3));
        meter.setMargins(u(5),u(15),u(5),u(4));summary.addView(progressSlot,meter);
        LinearLayout ends=group(true);
        elapsed=txt("",15,muted,false);remaining=txt("",15,light,true);
        stretch(ends,elapsed);ends.addView(remaining);summary.addView(ends,-1,u(25));
    }
    void updateSummary(){
        if(summary==null)return;
        int id=nav.focus;Show s=current(id);
        channelHeading.setText(server.stations.get(id).name);
        while(summaryHeader.getChildCount()>1)summaryHeader.removeViewAt(1);
        status(summaryHeader,s,false,light);
        summaryHeader.addView(logo(id,s),u(66),u(43));
        showHeading.setText(title(s));
        showTiming.setText(s==null?"":span(s));
        description.setText(s==null?"":s.description.isEmpty()?Words.text(R.string.ui_no_description_available_11):s.description);
        progressSlot.removeAllViews();
        long now=Show.now();
        if(s!=null)progressSlot.addView(progress(s.start,s.stop,now));
        elapsed.setText(s==null?"":Words.format(R.string.minutes_elapsed,Math.max(0,(now-s.start)/60)));
        remaining.setText(s==null?"":Words.text(R.string.ui_remaining_32)+Math.max(0,(s.stop-now+59)/60)+Words.text(R.string.ui_min_5));
    }
    void moveInList(int delta){
        nav.move(delta);resumePanel();
        stationBoard.move();updateSummary();startListTimer();
    }
    void slot(LinearLayout l,View v,int h){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(h-5));lp.setMargins(u(3),u(2),u(3),u(3));l.addView(v,lp);
    }
    void decorate(View v,boolean selected,boolean live){
        v.setBackground(rowPaint(RowTone.state(selected,live,RowTone.PLAIN)));
    }
    // Programm und Aufnahmearchiv
    void refreshData(){
        ui.removeCallbacks(refreshTick);
        if(!active||server==null)return;
        // Bounded deferral keeps timer polling alive even during a zap burst.
        long now=SystemClock.elapsedRealtime();
        if(!server.guide.isEmpty()&&movie==null&&loading()&&zap!=null){
            if(refreshLimit==0)refreshLimit=now+2400;
            if(now<refreshLimit){ui.postDelayed(refreshTick,Math.min(600,refreshLimit-now));return;}
        }
        refreshLimit=0;
        ui.postDelayed(refreshTick,n("refresh",60)*1000L);
        if(refreshing){ui.removeCallbacks(refreshTick);ui.postDelayed(refreshTick,2000);return;}
        refreshing=true;
        final NetJob job=new NetJob();refreshJob=job;
        Server src=server;
        final Set<String> watched=recordingSeen.isEmpty()||noticeServer!=src
                ?Collections.emptySet():new HashSet<>(recordingSeen.keySet());
        pool.execute(()->{
            boolean ok=true;
            try{src.refresh(job,()->ui.post(()->{
                if(refreshJob!=job||!active||isDestroyed()||server!=src||movie!=null)return;
                if((video()||programReplay!=null)&&!loading()&&n("restart",0)>0)checkOffer();
                if(fade.active()||holdKey!=0)return;
                if(page.equals("info")&&liveBar!=null&&liveBar.needsUpdate())redrawInfo();
                else if(page.equals("detail")&&displayedEvent==null&&current(channel)!=null)renderDetail();
            }));}catch(Exception e){ok=false;}
            java.util.List<Show> upcoming=null,finished=null;
            try{
                job.check();upcoming=src.archive(false,job);
                if(!watched.isEmpty()){
                    for(Show e:upcoming)if(e.recording())watched.remove(e.id);
                    if(!watched.isEmpty())finished=src.archive(true,job);
                }
            }catch(Exception ignored){}
            final java.util.List<Show> up=upcoming,done=finished;
            boolean loaded=ok;
            ui.post(()->{
                if(refreshJob!=job)return;
                refreshJob=null;refreshing=false;if(!active||server!=src||isDestroyed())return;
                recordingNotices(src,up,done);
                if(!loaded&&src.guide.isEmpty()&&!epgWarned){epgWarned=true;note(Words.text(R.string.ui_epg_unavailable_check_web_access_per_33));}
                // The guide callback has already bound the programme. A subsequent
                // DVR refresh usually changes only the two recording indicators.
                if(!loaded&&movie==null&&video()&&!loading()&&n("restart",0)>0)checkOffer();
                if(movie==null&&page.equals("info")&&!fade.active()&&holdKey==0&&liveBar!=null){
                    if(liveBar.needsUpdate())redrawInfo();
                    else liveBar.updateTimers();
                }
                if(page.equals("channels")&&holdKey==0&&!fade.active()){long until=listUntil;drawList();listUntil=until;ui.removeCallbacks(hide);if(!useNativePlayer)ui.postDelayed(hide,Math.max(1,until-SystemClock.elapsedRealtime()));}
                if(page.equals("grid")&&!fade.active())drawGrid();
            });
        });
    }
    long refreshLimit;
    boolean epgWarned;
    Server noticeServer;
    final Map<String,Show> recordingSeen=new HashMap<>();
    void recordingNotices(Server src,java.util.List<Show> upcoming,java.util.List<Show> finished){
        if(upcoming==null)return;
        if(upcoming.isEmpty()&&recordingSeen.isEmpty()&&noticeServer==src)return;
        boolean initial=noticeServer!=src;if(initial){noticeServer=src;recordingSeen.clear();}
        Map<String,Show> next=new HashMap<>();
        for(Show e:upcoming)if(e.recording()){next.put(e.id,e);if(!initial&&!recordingSeen.containsKey(e.id))internalNotice(Words.text(R.string.ui_recording_started_34),e.title);}
        if(finished!=null)for(Show e:finished)if(recordingSeen.containsKey(e.id)&&!next.containsKey(e.id))internalNotice(Words.text(R.string.ui_recording_finished_35),e.title);
        if(finished==null)for(Show e:recordingSeen.values())next.putIfAbsent(e.id,e);
        recordingSeen.clear();recordingSeen.putAll(next);
    }
    final Runnable refreshTick=this::refreshData;
    LinearLayout legends,playbackHints;
    LinearLayout table(String name,String title,String subtitle){
        boolean first=!page.equals(name);
        clear();page=name;startPanelIdle(SystemClock.uptimeMillis());
        LinearLayout l=group(false);panelSurface(l);l.setPadding(u(23),u(15),u(23),u(15));
        legends=outside(l,getResources().getDisplayMetrics().widthPixels*91/100,u(Overlay.PANEL),Gravity.CENTER,0);
        LinearLayout titleArea=group(true);
        LinearLayout caption=group(false);
        caption.addView(txt(title,25,light,true),-1,u(39));
        if(!subtitle.isEmpty())caption.addView(txt(subtitle,16,muted,false),-1,u(32));
        stretch(titleArea,caption);
        if(name.equals("schedule")){
            Show ref=scheduleList.isEmpty()?current(scheduleChannel):scheduleList.get(0);
            LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(u(79),u(54));
            badge.gravity=Gravity.TOP;badge.setMarginStart(u(12));badge.topMargin=u(3);
            titleArea.addView(logo(scheduleChannel,ref),badge);
        }
        l.addView(titleArea,-1,u(subtitle.isEmpty()?54:71));
        if(first)appear((View)l.getParent());return l;
    }
    long gridTime, gridOrigin;
    final Map<Integer,java.util.List<Show>> gridCache=new HashMap<>();
    private GuideRows guideRows;
    private boolean redrawQueued;
    int gridGeneration;
    int gridTool=GuideBar.GRID;
    final TextView[] gridButtons=new TextView[GuideBar.COUNT];
    final Runnable redrawGuide=()->{
        redrawQueued=false;
        if(active&&!fade.active()&&page.equals("grid")&&guideRows!=null)updateGridRows();
    };
    void cancelGridRedraw(){
        if(redrawQueued){ui.removeCallbacks(redrawGuide);redrawQueued=false;}
    }
    final Map<Integer,NetJob> gridJobs=new HashMap<>();
    void stopRows(){
        gridGeneration++;cancelGridRedraw();
        for(NetJob j:gridJobs.values())j.cancel();
        gridJobs.clear();
    }
    private String toolLabel(int tool){
        if(tool==GuideBar.BOUQUET)return Words.text(R.string.ui_select_bouquet_30);
        if(tool==GuideBar.TIME)return Words.text(R.string.ui_guide_timeline_70);
        return Words.text(R.string.ui_search_guide_39);
    }
    private void guideButton(LinearLayout parent,int tool,String label,int width){
        TextView v=txt(label,17,light,true);
        gridButtons[tool]=v;
        v.setPadding(u(12),0,u(12),0);
        v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        v.setIncludeFontPadding(true);
        v.setFocusable(false);
        v.setContentDescription(tool==GuideBar.BOUQUET?toolLabel(tool)+" · "+label:label);
        // Keep the dropdown arrow visible when a long bouquet name is ellipsized.
        MenuIcon end=new MenuIcon(tool==GuideBar.SEARCH?Kind.SEARCH:Kind.DROP,u(19),light);
        v.setCompoundDrawables(null,null,end,null);v.setCompoundDrawablePadding(u(6));
        v.setOnClickListener(clicked->{
            if(!page.equals("grid"))return;
            gridTool=tool;openGridTool();
        });
        if(tool!=GuideBar.BOUQUET)gap(parent);
        parent.addView(v,new LinearLayout.LayoutParams(width,u(38),width==0?1f:0f));
    }
    private void paintGuideBar(boolean opened){
        for(int i=0;i<gridButtons.length;i++){
            TextView v=gridButtons[i];if(v==null)continue;
            v.setBackground(rowPaint(RowTone.state(!opened&&gridTool==i,opened&&gridTool==i,RowTone.BUTTON)));
        }
        if(legends==null)return;
        legends.removeAllViews();
        if(opened){
            legends.addView(hint(Key.OK,Words.text(R.string.ui_select_65)));
        }else if(gridTool!=GuideBar.GRID){
            legends.addView(hint(Key.DOWN,"EPG"));gap(legends);
            legends.addView(hint(Key.OK,toolLabel(gridTool)));
        }else{
            legends.addView(hint(Key.OK,Words.text(R.string.label_details)));
        }
        space(legends);legends.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));
    }
    private void openGridTool(){
        if(gridTool==GuideBar.SEARCH){search("",0,this::drawGrid);return;}
        if(gridTool!=GuideBar.TIME&&gridTool!=GuideBar.BOUQUET)return;
        // These menus sit directly below the selected control. The underlying grid
        // stays attached. Row downloads may update the cache, never this menu.
        final boolean time=gridTool==GuideBar.TIME;
        final TextView anchor=gridButtons[gridTool];
        if(anchor==null||anchor.getWidth()==0)return;
        int[] p=new int[2],origin=new int[2];
        anchor.getLocationInWindow(p);layer.getLocationInWindow(origin);
        int x=p[0]-origin[0],y=p[1]-origin[1]+anchor.getHeight()+u(5);
        int items=time?2+GuideBar.scaleCount():nav.groups.size();
        int width=Math.min(layer.getWidth()-u(24),Math.max(anchor.getWidth(),u(292)));
        int height=Math.min(layer.getHeight()-y-u(68),u(16)+Math.min(8,items)*u(43));
        if(height<u(43))return;
        if(guideRows!=null)guideRows.stopReading();
        page="gridDrop";previous=this::drawGrid;
        paintGuideBar(true);
        FrameLayout mask=new FrameLayout(this);
        mask.setOnClickListener(v->drawGrid());mask.setFocusable(false);
        layer.addView(mask,new FrameLayout.LayoutParams(-1,-1));
        RemoteHint.Scroll list=new RemoteHint.Scroll(this);
        list.setFocusable(false);
        list.setBackground(PanelPaint.panel(day,255,u(17)));
        list.setPadding(u(8),u(8),u(13),u(8));
        list.setElevation(u(6));list.setClickable(true);
        FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(width,height,Gravity.TOP|Gravity.START);
        int anchorStart=layer.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL
                ?layer.getWidth()-x-anchor.getWidth():x;
        pos.setMarginStart(Math.max(u(12),Math.min(anchorStart,layer.getWidth()-width-u(12))));pos.topMargin=y;
        mask.addView(list,pos);
        LinearLayout rows=group(false);cycleRows=rows;list.addView(rows,new ScrollView.LayoutParams(-1,-2));
        TextView first=null;
        if(time){
            first=dropRow(rows,Words.text(R.string.ui_now_37),false,()->jump(false));
            dropRow(rows,Words.text(R.string.ui_prime_time_20_15_38),false,()->jump(true));
            for(int i=0;i<GuideBar.scaleCount();i++){
                final int key=GuideBar.scaleKey(i);
                int span=GuideLogic.hours(key);
                dropRow(rows,span+Words.text(R.string.ui_hours_71),hours()==span,()->{
                    save("guideScale",key);
                    gridTool=GuideBar.GRID;
                    if(gridTime>=gridOrigin+hours()*3600L)gridOrigin=gridTime/1800*1800;
                    drawGrid();
                });
            }
        }else{
            for(int i=0;i<nav.groups.size();i++){
                final int index=i;
                TextView v=dropRow(rows,nav.groups.get(i).title,i==nav.view,()->{
                    nav.browse(index,channel);gridIndex=nav.gridStart(channel);gridTool=GuideBar.GRID;drawGrid();
                });
                if(i==nav.view)first=v;
            }
        }
        if(first!=null)first.requestFocus();
        appear(list);
    }
    private TextView dropRow(LinearLayout rows,String label,boolean activeRow,Runnable choose){
        TextView v=txt(label,17,light,true);v.setPadding(u(10),0,u(10),0);
        v.setFocusable(true);v.setOnClickListener(ignored->choose.run());
        trackRow(v,activeRow,RowTone.PLAIN);slot(rows,v,43);
        return v;
    }
    void grid(){
        nav.open(channel);gridTool=GuideBar.GRID;gridIndex=nav.gridStart(channel);gridTime=Show.now();
        gridOrigin=gridTime/1800*1800;gridCache.clear();stopRows();drawGrid();
    }
    java.util.List<Show> gridShows(int id){
        java.util.List<Show> data=gridCache.get(id);
        if(data!=null)return data;
        data=server.guide.get(server.stations.get(id).id);
        return data==null?Collections.emptyList():data;
    }
    Show gridSelected(){
        if(nav.list().ids.isEmpty())return null;
        for(Show e:gridShows(nav.list().ids.get(gridIndex)))if(e.start<=gridTime&&e.stop>gridTime)return e;
        return null;
    }
    void gridMove(int dx,int dy){
        if(nav.list().ids.isEmpty())return;
        if(gridTool!=GuideBar.GRID||(dy<0&&gridIndex==0)){
            int old=gridTool;
            gridTool=GuideBar.move(old,dx,dy);
            if(old==gridTool)return;
            if(old==GuideBar.GRID||gridTool==GuideBar.GRID)drawGrid();
            else paintGuideBar(false);
            return;
        }
        gridIndex=Math.floorMod(gridIndex+dy,nav.list().ids.size());
        if(dx!=0){Show e=gridSelected();gridTime=e==null?gridTime+dx*1800:dx>0?e.stop:e.start-1;}
        gridTime=Math.max(Show.now()/1800*1800,Math.min(Show.now()+7*86400L-1,gridTime));
        if(guideRows==null||gridTime<gridOrigin||gridTime>=gridOrigin+hours()*3600L){
            gridOrigin=gridTime/1800*1800;
            drawGrid();
        }else{
            resumePanel();
            updateGridRows();
        }
    }
    void loadGridRow(int id){
        if(gridCache.containsKey(id)||gridJobs.containsKey(id))return;
        Server src=server;int generation=gridGeneration;
        NetJob job=new NetJob();gridJobs.put(id,job);
        job.enqueue(pool,()->{java.util.List<Show> result;
            try{job.check();result=src.schedule(src.stations.get(id).id,7,job);}
            catch(Exception e){result=Collections.emptyList();}
            if(job.cancelled())return;
            final java.util.List<Show> data=result;
            ui.post(()->{if(generation!=gridGeneration||server!=src||isDestroyed())return;
                if(gridJobs.get(id)!=job)return;
                gridJobs.remove(id);
                java.util.List<Show> fallback=src.guide.get(src.stations.get(id).id);
                gridCache.put(id,data.isEmpty()&&fallback!=null?fallback:data);
                if(page.equals("grid")&&!fade.active()&&!redrawQueued){
                    redrawQueued=true;
                    ui.postDelayed(redrawGuide,32);
                }
            });
        });
    }
    void drawGrid(){
        long origin=page.equals("grid")?panelIdle.anchor(SystemClock.uptimeMillis()):SystemClock.uptimeMillis();
        clear();page="grid";startPanelIdle(origin);
        LinearLayout l=group(false);panelSurface(l);l.setPadding(u(12),u(8),u(12),u(8));
        int width=getResources().getDisplayMetrics().widthPixels*96/100;
        int h=getResources().getDisplayMetrics().heightPixels;
        // Reserve the header and footer before measuring the programme rows.
        int panelHeight=Math.max(u(150),h-u(38)-u(Overlay.MARGIN)-u(Overlay.PILL)-u(Overlay.GAP));
        legends=outside(l,width,panelHeight,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,u(38));
        l.setGravity(Gravity.TOP);
        FrameLayout.LayoutParams clockPos=new FrameLayout.LayoutParams(u(76),u(26),Gravity.TOP|Gravity.END);clockPos.topMargin=u(6);clockPos.setMarginEnd((getResources().getDisplayMetrics().widthPixels-width)/2);layer.addView(new ClockBadge(this),clockPos);
        LinearLayout top=group(true);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        guideButton(top,GuideBar.BOUQUET,nav.list().title,0);
        guideButton(top,GuideBar.TIME,Words.text(R.string.ui_guide_timeline_40)+hours()+" h",u(248));
        guideButton(top,GuideBar.SEARCH,toolLabel(GuideBar.SEARCH),u(178));
        gap(top);
        top.addView(txt(date(gridOrigin),16,muted,false),-2,u(38));
        l.addView(top,-1,u(38));
        int rowHeight=Math.max(1,Math.min(u(42),(panelHeight-u(16)-u(38)-u(24)-u(Overlay.GUIDE_INFO))/GuideRows.COUNT));
        int logoWidth=u(90), timeline=width-u(24)-logoWidth;
        LinearLayout header=group(true);header.addView(new Space(this),logoWidth,u(24));
        FrameLayout ticks=new FrameLayout(this);header.addView(ticks,timeline,u(24));
        int ticksCount=hours()*2,windowSeconds=hours()*3600;
        for(int i=0;i<ticksCount;i++){TextView t=txt(tm(gridOrigin+i*1800),14,muted,false);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(timeline/ticksCount,u(24));lp.setMarginStart(i*timeline/ticksCount);ticks.addView(t,lp);}
        l.addView(header);
        guideRows=new GuideRows(this,l,rowHeight,logoWidth,timeline,windowSeconds);
        updateGridRows();
        paintGuideBar(false);
    }
    private void updateGridRows(){
        cancelGridRedraw();
        java.util.List<Integer> ids=nav.list().ids;
        int offset=Nav.startRow(gridIndex,ids.size(),GuideRows.COUNT);
        int end=Math.min(offset+GuideRows.COUNT,ids.size());
        java.util.Iterator<Map.Entry<Integer,NetJob>> iterator=gridJobs.entrySet().iterator();
        while(iterator.hasNext()){
            Map.Entry<Integer,NetJob> entry=iterator.next();
            int index=nav.list().position(entry.getKey());
            if(index<offset||index>=end){
                entry.getValue().cancel();
                iterator.remove();
            }
        }
        if(gridCache.size()>24)gridCache.keySet().retainAll(ids.subList(offset,end));
        for(int i=offset;i<end;i++)loadGridRow(ids.get(i));
        guideRows.update(ids,offset,gridIndex,gridTime,gridTool==GuideBar.GRID);
    }
    interface Task<T>{T run()throws Exception;}
    interface Result<T>{void accept(T result);}
    <T>void fetch(String title,Task<T> call,Result<T> done,Runnable back,NetJob job){
        panel("fetch",title,Words.text(R.string.ui_loading_data_from_tvheadend_41),640);previous=back;
        guideJob=job;
        int token=serial;
        pool.execute(()->{
            try{T data=call.run();ui.post(()->{if(token==serial&&!isDestroyed())done.accept(data);});}
            catch(Exception e){ui.post(()->{if(token!=serial||isDestroyed())return;panel("fetch",title,error(e),660);action(Words.text(R.string.ui_back_31),back).requestFocus();});}
        });
    }
    void openSchedule(int id,Runnable back){
        Server src=server;String key=src.stations.get(id).id;
        NetJob job=new NetJob();
        fetch(stationLabel(id),()->src.schedule(key,n("days",7),job),data->{
            scheduleList=data;scheduleReturn=back;scheduleChannel=id;epgIndex=0;
            drawSchedule();
        },back,job);
    }
    void drawSchedule(){
        LinearLayout l=table("schedule",stationLabel(scheduleChannel)+Words.text(R.string.ui_guide_42),"");
        drawRows(l,scheduleList,epgIndex);
        LinearLayout footer=legends;
        footer.addView(hint(Key.LEFT,Words.text(R.string.ui_previous_channel_43)));
        space(footer);
        footer.addView(hint(Key.OK,Words.text(R.string.ui_details_recording_44)));
        space(footer);
        footer.addView(hint(Key.RIGHT,Words.text(R.string.ui_next_channel_45)));
    }

    LinearLayout listBody(LinearLayout panel,int first,int total,int visible,int height) {
        LinearLayout section=group(true);
        panel.addView(section,-1,u(height));
        LinearLayout rows=group(false);
        rows.setGravity(Gravity.TOP);
        section.addView(rows,new LinearLayout.LayoutParams(0,-1,1));
        if(total>visible) section.addView(RemoteHint.listRail(this,first,total,visible),u(26),-1);
        return rows;
    }
    void drawRows(LinearLayout l,java.util.List<Show> data,int index){
        int top=Nav.startRow(index,data.size(),6);
        LinearLayout rows=listBody(l,top,data.size(),6,410);
        if(data.isEmpty())rows.addView(txt(Words.text(R.string.ui_no_entries_46),19,muted,false),-1,-1);
        for(int i=top;i<Math.min(data.size(),top+6);i++){
            Show s=data.get(i);LinearLayout row=group(true);row.setPadding(u(10),0,u(10),0);
            boolean on=i==index;int color=light;
            decorate(row,on,s.on());
            LinearLayout col=group(false);
            col.addView(txt(s.title,19,color,true));
            col.addView(txt(date(s.start)+"    ·    "+span(s),15,muted,false));
            stretch(row,col);
            status(row,s,true,color);
            row.addView(txt(s.duration()+Words.text(R.string.ui_min_5),16,muted,false));
            slot(rows,row,67);
        }
    }
    private final String[] archiveSelection={"","",""};
    private java.util.List<Show> completedCache,upcomingCache;
    private long completedAt,upcomingAt;
    private String archiveStatus="";
    private boolean archiveReading;
    void library(int t,Runnable back){
        completedCache=upcomingCache=null;
        java.util.Arrays.fill(archiveSelection,"");
        archiveReturn=back;
        openArchiveTab(t);
    }
    void openArchiveTab(int target){
        tab=target;
        long age=SystemClock.elapsedRealtime()-(target==0?completedAt:upcomingAt);
        java.util.List<Show> cached=target==0?completedCache:upcomingCache;
        if(cached!=null&&age<30000){
            applyArchive(cached);return;
        }
        // Keep the header and remote navigation available during a request.
        recordings=new ArrayList<>();archiveIndex=0;
        archiveStatus=Words.text(R.string.ui_loading_recordings_47);drawArchive();
        int token=serial;Server src=server;
        NetJob job=new NetJob();guideJob=job;
        pool.execute(()->{
            try{
                java.util.List<Show> items=src.archive(target==0,job);
                ui.post(()->{
                    if(token!=serial||guideJob!=job||server!=src||isDestroyed())return;
                    guideJob=null;
                    if(target==0){completedCache=items;completedAt=SystemClock.elapsedRealtime();}
                    else{upcomingCache=items;upcomingAt=SystemClock.elapsedRealtime();}
                    applyArchive(items);
                });
            }catch(Exception e){
                ui.post(()->{
                    if(token!=serial||guideJob!=job||server!=src||isDestroyed())return;
                    guideJob=null;archiveStatus=error(e);drawArchive();
                });
            }
        });
    }
    void applyArchive(java.util.List<Show> items){
        archiveStatus="";archiveIndex=0;recordings=new ArrayList<>();
        for(Show s:items)if(Playback.includeRecording(tab,s.recording())){
            if(s.id.equals(archiveSelection[tab]))archiveIndex=recordings.size();
            recordings.add(s);
        }
        drawArchive();
    }
    String archiveLabel(int tab,int delta){return (new String[]{Words.text(R.string.ui_completed_recordings_393),Words.text(R.string.ui_scheduled_recordings_394),Words.text(R.string.ui_active_recordings_395)})[Playback.archiveTab(tab,delta)];}
    void drawArchive(){
        boolean opening=!page.equals("archive");
        clear();page="archive";archiveReading=false;
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        Overlay layout=new Overlay(dm.widthPixels,dm.heightPixels,false,false);
        int width=dm.widthPixels*94/100,pad=u(Overlay.LIST_PAD);
        LinearLayout window=group(false);panelSurface(window);
        window.setPadding(u(16),pad,u(16),pad);
        legends=outside(window,width,layout.listHeight,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,layout.listTop);
        addClock(layout);
        addHeader(window,listHeader(width-2*u(16),archiveLabel(tab,-1),
            archiveLabel(tab,0),archiveLabel(tab,1),20));
        if(recordings.isEmpty()){
            TextView empty=prose(archiveStatus.isEmpty()?(new String[]{Words.text(R.string.ui_no_completed_recordings_396),Words.text(R.string.ui_no_scheduled_recordings_397),Words.text(R.string.ui_no_active_recordings_398)})[tab]:archiveStatus,19);
            empty.setTextColor(muted);empty.setGravity(Gravity.CENTER);
            stretch(window,empty);
        }else{
            LinearLayout row=group(true);stretch(window,row);
            stationBoard=new StationList(this,false,true,recordings);
            row.addView(stationBoard,new LinearLayout.LayoutParams(0,-1,59));
            attachSummary(row,true);
            updateArchiveSummary();
        }
        archiveLegends();
        if(opening)appear((View)window.getParent());
    }
    void archiveLegends(){
        legends.removeAllViews();
        if(archiveReading){
            legends.addView(hint(Key.UP,Words.text(R.string.ui_up_48)));gap(legends);
            legends.addView(hint(Key.DOWN,Words.text(R.string.ui_down_49)));space(legends);
            legends.addView(hint(Key.OK,Words.text(R.string.ui_back_to_list_50)));
        }else{
            if(!recordings.isEmpty()){
                legends.addView(hint(Key.OK,tab==0?Words.text(R.string.ui_playback_details_51):tab==1?Words.text(R.string.ui_schedule_details_52):Words.text(R.string.label_details)));
                gap(legends);legends.addView(hint(Key.HOLD,Words.text(R.string.ui_scroll_text_53)));
                if(tab==0){gap(legends);legends.addView(hint(Key.PLAY,Words.text(R.string.ui_play_54)));}
            }else legends.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));
            space(legends);
            if(archiveStatus.isEmpty()){
                legends.addView(badge(recordings.size()+(recordings.size()==1?Words.text(R.string.ui_recording_55):Words.text(R.string.ui_recordings_56)),15),-2,u(Overlay.PILL));
            }
        }
    }
    void toggleArchiveReading(){
        if(recordings.isEmpty()||reading==null)return;
        archiveReading=!archiveReading;
        reading.setBackground(archiveReading?rowPaint(RowTone.ACTIVE):null);
        archiveLegends();
    }
    void moveArchive(int dx,int dy){
        if(dx!=0){openArchiveTab(Playback.archiveTab(tab,dx));return;}
        if(recordings.isEmpty())return;
        if(archiveReading){readBy(dy,false);return;}
        archiveIndex=Math.floorMod(archiveIndex+dy,recordings.size());
        stationBoard.move();updateArchiveSummary();
    }
    void updateArchiveSummary(){
        Show s=recordings.get(archiveIndex);archiveSelection[tab]=s.id;
        Integer id=server.index.get(s.channel);
        channelHeading.setText(id==null?s.name:server.stations.get(id).name);
        while(summaryHeader.getChildCount()>1)summaryHeader.removeViewAt(1);
        if(tab!=0)status(summaryHeader,s,false,light);
        if(id!=null)summaryHeader.addView(logo(id,s),u(66),u(43));
        showHeading.setText(title(s));
        long at=tab==0?s.real:s.start;
        showTiming.setText(Words.format(R.string.show_timing,longDate(at),tm(at),s.duration()));
        description.setText(s.description.isEmpty()?Words.text(R.string.ui_no_description_available_11):s.description);
        reading.scrollTo(0,0);manualRead=false;restartAutoRead();
        progressSlot.removeAllViews();
        if(tab==0){
            long position=resume(s);
            if(position>0)progressSlot.addView(progress(0,Math.max(1,s.stop-s.start)*1000L,position));
            elapsed.setText(position>0?Words.text(R.string.ui_resume_at_58)+clock(position):"");
            remaining.setText(position>0?"":Words.text(R.string.ui_completed_59));
        }else if(tab==1){
            elapsed.setText(Words.format(R.string.record_before,s.before));
            remaining.setText(Words.format(R.string.record_after,s.after));
        }else{
            long now=Show.now();
            progressSlot.addView(progress(s.real,s.stop+s.after*60L,now));
            elapsed.setText(Words.format(R.string.record_since,Math.max(0,(now-s.real)/60)));
            remaining.setText(Words.format(R.string.record_until,tm(s.stop+s.after*60L)));
        }
    }
    String recorded(Show s){return Words.text(R.string.ui_recorded_on_64)+longDate(s.real)+"   ·   "+tm(s.real)+Words.text(R.string.ui__23);}
    void recordingCard(Show s,Runnable back){
        previous=back;clear();page="record";
        LinearLayout sheet=group(false);sheet.setPadding(u(27),u(22),u(27),u(22));panelSurface(sheet);
        LinearLayout footer=outside(sheet,u(944),u(480),Gravity.CENTER,0);
        footer.addView(hint(Key.UP,Words.text(R.string.ui_up_48)));gap(footer);footer.addView(hint(Key.DOWN,Words.text(R.string.ui_down_49)));
        space(footer);footer.addView(hint(Key.OK,Words.text(R.string.ui_select_65)));
        LinearLayout heading=group(true);Integer id=server.index.get(s.channel);
        if(id!=null)heading.addView(logo(id,s),u(73),u(50));
        LinearLayout names=group(false);names.setPadding(u(12),0,0,0);
        names.addView(txt((id==null?s.name:stationLabel(id))+"    ·    "+recorded(s)+"    ·    "+s.duration()+Words.text(R.string.ui_min_5),16,muted,true));
        names.addView(txt(s.title,28,light,true));stretch(heading,names);sheet.addView(heading,-1,u(72));
        reading=reader(s.description);stretch(sheet,reading);

        LinearLayout controls=group(true);sheet.addView(controls,-1,u(63));
        long mark=resume(s);
        TextView play=cardAction(controls,mark>0?Words.text(R.string.ui_resume_at_66)+clock(mark):Words.text(R.string.ui_play_67),()->playRecording(s,mark));
        if(mark>0){
            cardAction(controls,Words.text(R.string.ui_start_over_68),()->playRecording(s,0));
            cardAction(controls,Words.text(R.string.ui_clear_position_69),()->{prefs.edit().remove(bookmark(s)).apply();recordingCard(s,back);});
        }
        cardAction(controls,Words.text(R.string.ui_back_31),back);play.requestFocus();
        appear((View)sheet.getParent());
    }
    TextView cardAction(LinearLayout bar,String text,Runnable run){
        TextView v=txt(text,16,light,true);v.setGravity(Gravity.CENTER);v.setFocusable(true);
        v.setSingleLine(false);v.setMaxLines(2);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(u(4),0,u(4),0);
        v.setOnClickListener(ignored->run.run());
        trackRow(v,false,RowTone.BUTTON);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,RemoteHint.height(this,48),1);lp.setMargins(u(5),0,u(5),0);bar.addView(v,lp);
        return v;
    }
    // Keep the search and results separate so Back restores the selected row.
    int hours(){return GuideLogic.hours(n("guideScale",0));}
    void jump(boolean prime){
        gridTime=prime?GuideLogic.prime(Show.now(),java.util.TimeZone.getDefault()):Show.now();
        gridOrigin=gridTime/1800*1800;gridTool=GuideBar.GRID;drawGrid();
    }
    String[] genres(){return new String[]{Words.text(R.string.ui_all_genres_72),Words.text(R.string.ui_film_drama_73),Words.text(R.string.ui_news_74),Words.text(R.string.label_show),Words.text(R.string.ui_sports_75),Words.text(R.string.ui_children_76),Words.text(R.string.ui_music_77),Words.text(R.string.ui_arts_78),Words.text(R.string.ui_society_79),Words.text(R.string.ui_education_80),Words.text(R.string.ui_leisure_81)};}
    void search(String term,int genre,Runnable back){
        previous=back;panel("tools",Words.text(R.string.ui_search_guide_39),Words.text(R.string.ui_all_channels_title_and_description_82),780);
        EditText query=field(Words.text(R.string.ui_search_term_83),term,InputType.TYPE_CLASS_TEXT);
        query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(96)});
        Runnable submit=()->{
            String q=val(query);
            if(q.isEmpty()&&genre==0){note(Words.text(R.string.ui_enter_a_search_term_or_select_a_genr_84));return;}
            findShows(q,genre,0,back);
        };
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        query.setOnEditorActionListener((v,a,e)->{if(a!=EditorInfo.IME_ACTION_SEARCH)return false;submit.run();return true;});
        action("Genre   ·   "+genres()[genre],()->{
            String q=val(query);previous=()->search(q,genre,back);panel("tools","Genre","",560);
            String[] filters=genres();
            for(int i=0;i<filters.length;i++){
                int pos=i;TextView v=action(filters[i],()->search(q,pos,back));if(i==genre){trackRow(v,true,RowTone.PLAIN);v.requestFocus();}
            }
        });
        TextView go=action(Words.text(R.string.ui_search_85),submit);
        action(Words.text(R.string.ui_reset_86),()->search("",0,back));
        if(genre!=0||!term.isEmpty())go.requestFocus();else query.requestFocus();
    }
    void findShows(String q,int genre,int offset,Runnable back){
        Server src=server;NetJob job=new NetJob();
        fetch(Words.text(R.string.ui_search_guide_39),()->new GuideSearch(src,q,genre*16,offset,job),
            data->results(q,genre,offset,back,data,0),()->search(q,genre,back),job);
    }
    void results(String q,int genre,int offset,Runnable back,GuideSearch data,int selected){
        previous=()->search(q,genre,back);
        panel("tools",Words.text(R.string.ui_search_guide_39),genres()[genre]+"   ·   "+q+"   ·   "+(offset/GuideSearch.PAGE+1),960);
        if(data.hits.isEmpty())action(Words.text(R.string.ui_no_results_edit_search_87),previous).requestFocus();
        if(offset>0)action(Words.text(R.string.ui_previous_page_88),()->findShows(q,genre,Math.max(0,offset-GuideSearch.PAGE),back));
        for(int i=0;i<data.hits.size();i++){
            int pos=i;Show s=data.hits.get(i);
            String row=date(s.start)+"  "+tm(s.start)+"    "+s.name+"   ·   "+mark(s)+" "+s.title;
            TextView v=action(row,()->event(s,()->results(q,genre,offset,back,data,pos)));
            v.setMaxLines(2);v.setEllipsize(TextUtils.TruncateAt.END);
            if(pos==selected)v.requestFocus();
        }
        if(data.next>=0)action(Words.text(R.string.ui_more_results_89),()->findShows(q,genre,data.next,back));
    }
    void eventMore(Show s,Runnable back){
        previous=back;panel("tools",s.title,s.name+"   ·   "+date(s.start)+"  "+tm(s.start),810);
        action(Words.text(R.string.ui_back_31),back).requestFocus();
        if(s.start>Show.now()){
            boolean set=alarmAt(s,false)>=0;
            action(set?Words.text(R.string.ui_remove_reminder_90):Words.text(R.string.ui_remind_me_one_minute_before_91),()->{toggleAlarm(s,false);back.run();});
        }
        action(Words.text(R.string.ui_record_series_92),()->{
            Runnable cancel=()->eventMore(s,back);
            previous=cancel;panel("confirm",Words.text(R.string.ui_record_series_92),s.name+"   ·   "+s.title,810);
            body.addView(label(Words.text(R.string.ui_all_programmes_with_this_exact_title_93),16,light,false));
            action(Words.text(R.string.ui_cancel_94),cancel).requestFocus();
            action(Words.text(R.string.ui_create_series_rule_95),()->{
                Server src=server;String config=prefs.getString("dvrConfig","");
                writeRule(()->{Series.create(src,s,config);return true;});
            });
        });
        action(Words.text(R.string.ui_series_rules_96),this::rules);
    }
    void rules(){
        Server src=server;NetJob job=new NetJob();
        fetch(Words.text(R.string.ui_series_rules_96),()->Series.list(src,job),items->{
            previous=this::programMenu;panel("tools",Words.text(R.string.ui_series_rules_96),"TVHeadend · JusTVH",850);
            action(Words.text(R.string.ui_back_31),previous).requestFocus();
            int count=0;
            for(Series r:items.values())if(r.ours()){
                count++;
                Integer id=server.index.get(r.channel);
                action((r.enabled?Words.text(R.string.ui_on_97):Words.text(R.string.ui_off_98))+"    "+(id==null?"—":stationLabel(id))+"    "+r.name,()->rule(r));
            }
            if(count==0)body.addView(label(Words.text(R.string.ui_no_justvh_series_rules_99),16,muted,false));
        },this::programMenu,job);
    }
    void rule(Series r){
        previous=this::rules;panel("tools",r.name,r.enabled?Words.text(R.string.ui_active_100):Words.text(R.string.ui_inactive_101),760);
        action(Words.text(R.string.ui_back_31),previous).requestFocus();
        action(Words.text(R.string.edit_rule_title),()->editRule(r));
        action(r.enabled?Words.text(R.string.ui_pause_rule_102):Words.text(R.string.ui_enable_rule_103),()->checkRule(r,false));
        action(Words.text(R.string.ui_delete_rule_104),()->checkRule(r,true));
    }
    void editRule(Series r){
        previous=()->rule(r);
        panel("tools",Words.text(R.string.edit_rule_title),r.name,810);
        EditText title=field(Words.text(R.string.exact_title),r.name,InputType.TYPE_CLASS_TEXT);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(240)});
        action(Words.text(R.string.ui_cancel_94),previous).requestFocus();
        action(Words.text(R.string.review_rule),()->{
            String value=val(title);
            if(value.isEmpty()||value.equals(r.name)){title.requestFocus();return;}
            previous=()->editRule(r);
            panel("confirm",Words.text(R.string.edit_rule_title),r.name+"  →  "+value,810);
            body.addView(label(Words.text(R.string.ui_tvheadend_will_recalculate_the_sched_106),16,light,false));
            action(Words.text(R.string.ui_cancel_94),previous).requestFocus();
            action(Words.text(R.string.save_rule),()->{Server src=server;writeRule(()->{r.retitle(src,value);return true;});});
        });
    }
    void checkRule(Series r,boolean delete){
        previous=()->rule(r);
        String what=delete?Words.text(R.string.ui_delete_rule_104):r.enabled?Words.text(R.string.ui_pause_rule_102):Words.text(R.string.ui_enable_rule_103);
        panel("confirm",what,r.name,800);
        body.addView(label(delete?Words.text(R.string.ui_this_also_removes_all_pending_timers_105):Words.text(R.string.ui_tvheadend_will_recalculate_the_sched_106),16,light,false));
        action(Words.text(R.string.ui_cancel_94),previous).requestFocus();
        action(what,()->{Server src=server;writeRule(()->{r.change(src,delete);return true;});});
    }
    void writeRule(Task<Boolean> task){
        if(working)return;
        working=true;panel("saving","TVHeadend",Words.text(R.string.ui_checking_series_rule_107),690);
        pool.execute(()->{
            Exception failure=null;
            try{task.run();}catch(Exception ex){failure=ex;}
            final Exception problem=failure;
            ui.post(()->{
                working=false;if(isDestroyed())return;
                refreshData();
                if(problem==null){note(Words.text(R.string.ui_change_confirmed_108));rules();return;}
                previous=this::programMenu;panel("errorNotice",Words.text(R.string.ui_change_not_confirmed_109),error(problem),810);
                action(Words.text(R.string.ui_check_series_rules_110),this::rules).requestFocus();
            });
        });
    }

    final ArrayList<String> recent=new ArrayList<>();
    final Map<String,String> recentGroups=new HashMap<>();
    final ArrayList<Show> alarms=new ArrayList<>();
    final Set<Show> switches=new HashSet<>(),warned=new HashSet<>();
    final Runnable alarmTick=this::checkAlarms;
    String localKey;
    private boolean historyDirty;
    private final Runnable writeHistory=this::flushHistory;
    private void flushHistory(){
        ui.removeCallbacks(writeHistory);
        if(!historyDirty||localKey==null)return;
        try{
            org.json.JSONArray list=new org.json.JSONArray();
            for(String id:recent)list.put(new JSONObject().put("channel",id).put("group",recentGroups.get(id)));
            prefs.edit().putString(localKey+".recent",list.toString()).apply();
            historyDirty=false;
        }catch(org.json.JSONException ignored){}
    }
    void resetLocal(){
        flushHistory();
        ui.removeCallbacks(alarmTick);recent.clear();recentGroups.clear();alarms.clear();switches.clear();warned.clear();
    }
    void loadLocal(){
        resetLocal();
        String account=server.ep.base+"\n"+server.cfg.optString("user");
        localKey="guide."+java.util.UUID.nameUUIDFromBytes(account.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try{
            // 0.4.2 stored both arrays together. Prefer the separate history
            // once written, even if a legacy timer snapshot still contains it.
            org.json.JSONArray list=new org.json.JSONArray(prefs.getString(localKey,"[]"));
            boolean split=prefs.contains(localKey+".recent");
            org.json.JSONArray history=list;
            if(split){
                try{history=new org.json.JSONArray(prefs.getString(localKey+".recent","[]"));}
                catch(org.json.JSONException corrupt){history=new org.json.JSONArray();}
            }
            for(int i=0;i<history.length()&&recent.size()<10;i++){
                JSONObject o=history.optJSONObject(i);
                if(o==null||!o.has("group"))continue;
                String id=o.optString("channel");
                if(server.index.containsKey(id)&&!recent.contains(id)){
                    recent.add(id);recentGroups.put(id,o.optString("group"));
                }
            }
            if(!split&&!recent.isEmpty()){historyDirty=true;flushHistory();}
            for(int i=0;i<list.length();i++){
                JSONObject o=list.getJSONObject(i);String id=o.optString("channel");
                if(!server.index.containsKey(id))continue;
                if(!o.has("group")){
                    Show s=new Show(o);if(s.start<=Show.now()||alarms.size()>=64)continue;
                    alarms.add(s);if(o.optBoolean("switch"))switches.add(s);if(o.optBoolean("warned"))warned.add(s);
                }
            }
        }catch(org.json.JSONException ignored){resetLocal();}
        armAlarms();
    }
    void saveLocal(){
        try{
            org.json.JSONArray list=new org.json.JSONArray();
            for(Show s:alarms)list.put(new JSONObject().put("channel",s.channel).put("eventId",s.event)
                .put("title",s.title).put("start",s.start).put("stop",s.stop).put("switch",switches.contains(s)).put("warned",warned.contains(s)));
            prefs.edit().putString(localKey,list.toString()).apply();
        }catch(org.json.JSONException e){note(Words.text(R.string.ui_could_not_save_111));}
    }
    void seen(String id,String group){
        if(!recent.isEmpty()&&id.equals(recent.get(0))&&group.equals(recentGroups.get(id)))return;
        GuideLogic.visit(recent,id);recentGroups.keySet().retainAll(recent);recentGroups.put(id,group);
        historyDirty=true;ui.removeCallbacks(writeHistory);ui.postDelayed(writeHistory,1300);
    }
    void recall(String id){
        Integer station=server.index.get(id);if(station==null){note(Words.text(R.string.ui_no_previous_channel_112));return;}
        for(int i=0;i<nav.groups.size();i++){
            Nav.Group group=nav.groups.get(i);
            if(group.key.equals(recentGroups.get(id))&&group.position(station)>=0){nav.active=i;break;}
        }
        choose(station);
    }
    void history(){
        previous=this::programMenu;panel("tools",Words.text(R.string.ui_recent_channels_113),"",690);
        if(recent.isEmpty())action(Words.text(R.string.ui_back_31),previous).requestFocus();
        for(String id:recent){
            Integer index=server.index.get(id);if(index==null)continue;
            TextView v=action(stationLabel(index),()->recall(id));
            if(index==channel)trackRow(v,true,RowTone.PLAIN);
            if(id.equals(GuideLogic.previous(recent,server.stations.get(channel).id)))v.requestFocus();
        }
    }
    int alarmAt(Show item,boolean change){
        for(int i=0;i<alarms.size();i++){
            Show s=alarms.get(i);if(s.start==item.start&&s.same(item)&&switches.contains(s)==change)return i;
        }
        return -1;
    }
    void removeAlarm(Show s){alarms.remove(s);switches.remove(s);warned.remove(s);}
    void toggleAlarm(Show s,boolean change){
        int at=alarmAt(s,change);
        if(at>=0)removeAlarm(alarms.get(at));
        else{
            if(s.start<=Show.now()){note(Words.text(R.string.ui_programme_already_started_114));return;}
            if(alarms.size()>=64){note(Words.text(R.string.ui_timer_list_full_115));return;}
            for(Show a:alarms)if(a.start==s.start&&(a.channel.equals(s.channel)||(change&&switches.contains(a)))){
                note(Words.text(R.string.ui_time_conflict_remove_the_existing_ti_116));return;
            }
            alarms.add(s);if(change)switches.add(s);
            note((change?Words.text(R.string.ui_switch_timer_117):Words.text(R.string.ui_reminder_118))+"   ·   "+tm(s.start));
        }
        saveLocal();armAlarms();
    }
    void armAlarms(){
        ui.removeCallbacks(alarmTick);
        if(!active||alarms.isEmpty())return;
        long next=Show.now()+60;
        for(Show s:alarms)next=Math.min(next,s.start-(warned.contains(s)?0:60));
        ui.postDelayed(alarmTick,Math.max(0,next*1000-System.currentTimeMillis()));
    }
    void checkAlarms(){
        if(!active||server==null)return;
        long now=Show.now();boolean changed=false;
        for(Show s:new ArrayList<>(alarms)){
            boolean change=switches.contains(s);
            int due=GuideLogic.due(s.start,now,warned.contains(s));
            if(due==0)continue;
            changed=true;
            if(due==1){
                warned.add(s);
                internalNotice(change?Words.text(R.string.ui_switch_timer_117):Words.text(R.string.ui_reminder_118),tm(s.start)+"   "+s.title);
            }else{
                removeAlarm(s);
                if(due==2&&change&&s.stop>now){
                    Integer id=server.index.get(s.channel);
                    if(id!=null&&!working&&!nativeAway&&!page.equals("zLoading")&&!page.equals("phone")&&!page.equals("setup")&&!page.equals("options")&&!page.equals("loading")&&!page.equals("forget"))choose(id);
                    else note(Words.text(R.string.ui_channel_change_skipped_119));
                }
            }
        }
        if(changed){saveLocal();if(page.equals("alarms"))alarmList();}
        armAlarms();
    }
    void alarmList(){
        previous=this::programMenu;panel("alarms",Words.text(R.string.ui_timers_reminders_120),Words.text(R.string.ui_only_while_the_app_is_open_fixed_sta_121),850);
        action(Words.text(R.string.ui_back_31),previous).requestFocus();
        alarms.sort(java.util.Comparator.comparingLong(s->s.start));
        for(Show s:alarms){
            String kind=switches.contains(s)?Words.text(R.string.ui_switch_timer_117):Words.text(R.string.ui_reminder_118);
            String row=date(s.start)+"  "+tm(s.start)+"    "+stationLabel(server.index.get(s.channel))+"   ·   "+s.title;
            action(kind+"    "+row,()->{
                previous=this::alarmList;panel("confirm",kind,row,790);
                action(Words.text(R.string.ui_cancel_94),previous).requestFocus();
                action(Words.text(R.string.ui_delete_122),()->{removeAlarm(s);saveLocal();armAlarms();alarmList();});
            });
        }
        if(alarms.isEmpty())body.addView(label(Words.text(R.string.ui_no_timers_or_reminders_123),16,muted,false));
    }
    String language(String key){return GuideLogic.language(n(key,0),java.util.Locale.getDefault().getLanguage());}
    void internalNotice(String title,String message){
        if(!active)return;
        if(smartPopup!=null){note(title+" · "+message);return;}
        SmartEvents.Event e=new SmartEvents.Event();e.title=title;e.message=message;e.icon="";e.stream="";e.severity="info";e.seconds=12;showSmart(e);
    }
    void event(Show s,Runnable back){
        if(s==null){note(Words.text(R.string.ui_no_programme_available_124));return;}
        if(!s.id.isEmpty()&&tab==0){recordingCard(s,back);return;}
        previous=back;Integer id=server.index.get(s.channel);
        panel("event",s.title,(id!=null?stationLabel(id):s.name)+"   ·   "+date(s.start)+"   "+span(s),980);
        if(s.id.isEmpty())startPanelIdle(SystemClock.uptimeMillis());
        LinearLayout sheet=(LinearLayout)scroll.getParent();LinearLayout controls=group(true);sheet.addView(controls,0,new LinearLayout.LayoutParams(-1,u(52)));
        TextView backButton=cardAction(controls,Words.text(R.string.ui_back_31),back);
        Show t=s.id.isEmpty()?server.timer(s):s;
        if(t!=null&&t.recording())body.addView(label(Words.text(R.string.ui_recording_in_progress_125),16,0xffff4952,true));
        else if(t!=null&&t.scheduled()){
            cardAction(controls,Words.text(R.string.ui_cancel_recording_126),()->confirm(t,null,true,()->event(s,back)));
            action(Words.text(R.string.ui_edit_schedule_127),()->edit(t,new Server.Change(t.before,t.after,t.priority,t.config),()->event(s,back),0));
        }else if(s.id.isEmpty()&&s.stop>Show.now())cardAction(controls,s.on()?Words.text(R.string.ui_record_now_128):Words.text(R.string.ui_schedule_recording_129),()->edit(s,new Server.Change(n("pre",0),n("post",0),n("pri",6),prefs.getString("dvrConfig","")),()->event(s,back),0));
        if(id!=null&&s.start>Show.now()){
            boolean set=alarmAt(s,true)>=0;
            cardAction(controls,set?Words.text(R.string.ui_remove_switch_timer_130):Words.text(R.string.ui_switch_timer_117),()->{toggleAlarm(s,true);event(s,back);});
        }
        if(id!=null&&s.id.isEmpty()&&s.stop>Show.now())cardAction(controls,Words.text(R.string.ui_more_131),()->eventMore(s,()->event(s,back)));
        if(id!=null&&s.on())action(Words.text(R.string.ui_watch_live_132),()->{
            if(nav.list().position(id)>=0&&nav.groups.get(nav.active).position(id)<0)nav.active=nav.view;
            choose(id);
        });
        reading=reader(s.description);body.addView(reading,-1,u(160));
        for(int i=0;i<controls.getChildCount();i++)if(controls.getChildAt(i) instanceof TextView)eventActions.add((TextView)controls.getChildAt(i));
        for(int i=0;i<body.getChildCount();i++){View v=body.getChildAt(i);if(v instanceof TextView&&v.isClickable())eventActions.add((TextView)v);}
        legends.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));gap(legends);legends.addView(hint(Key.UP,Words.text(R.string.ui_scroll_text_53)));space(legends);legends.addView(hint(Key.OK,Words.text(R.string.ui_select_65)));backButton.requestFocus();
    }
    String priority(int p){
        String[] labels={Words.text(R.string.ui_very_high_133),Words.text(R.string.ui_high_134),Words.text(R.string.label_normal),Words.text(R.string.ui_low_135),Words.text(R.string.ui_very_low_136),Words.text(R.string.ui_not_set_137),Words.text(R.string.ui_server_default_138)};
        return p>=0&&p<labels.length?labels[p]:String.valueOf(p);
    }
    interface Delta{void step(int delta);}
    TextView adjust(String k,String value,Delta op){
        TextView v=action(k+"     "+value,()->op.step(1));
        v.setOnKeyListener((v1,key,e)->{
            if(key!=21&&key!=22)return false;
            if(e.getAction()==0)op.step(key==22?1:-1);
            return true;
        });return v;
    }
    String configLabel(String k){
        synchronized(server.dvrProfiles){return k.isEmpty()?Words.text(R.string.ui_server_default_138):server.dvrProfiles.getOrDefault(k,Words.text(R.string.ui_current_profile_139));}
    }
    String nextConfig(String key,int step,boolean create){
        ArrayList<String> keys=new ArrayList<>();if(create)keys.add("");
        synchronized(server.dvrProfiles){keys.addAll(server.dvrProfiles.keySet());}
        if(!keys.contains(key))keys.add(key);
        return keys.get(Math.floorMod(keys.indexOf(key)+step,keys.size()));
    }
    void edit(Show s,Server.Change ch,Runnable back,int focus){
        previous=back;panel("edit",s.title,Words.text(R.string.ui_0_min_uses_the_server_default_140),800);
        TextView[] rows={
            adjust(Words.text(R.string.ui_start_padding_141),ch.pre+Words.text(R.string.ui_min_5),d->{ch.pre=Math.max(0,Math.min(120,ch.pre+d));edit(s,ch,back,0);}),
            adjust(Words.text(R.string.ui_end_padding_142),ch.post+Words.text(R.string.ui_min_5),d->{ch.post=Math.max(0,Math.min(180,ch.post+d));edit(s,ch,back,1);}),
            adjust(Words.text(R.string.ui_priority_143),priority(ch.pri),d->{ch.pri=Math.floorMod(ch.pri+d,7);edit(s,ch,back,2);}),
            adjust(Words.text(R.string.ui_recording_profile_144),configLabel(ch.config),d->{ch.config=nextConfig(ch.config,d,s.id.isEmpty());edit(s,ch,back,3);}),
            action(s.id.isEmpty()?Words.text(R.string.ui_schedule_recording_145):Words.text(R.string.ui_apply_changes_146),()->confirm(s,ch,false,()->edit(s,ch,back,4)))
        };rows[focus].requestFocus();
    }
    void confirm(Show s,Server.Change ch,boolean cancel,Runnable back){
        previous=back;
        String what=cancel?Words.text(R.string.ui_cancel_this_recording_147):s.id.isEmpty()?Words.text(R.string.ui_schedule_recording_129):Words.text(R.string.ui_edit_schedule_127);
        panel("confirm",what+"?",date(s.start)+"    "+span(s),730);
        body.addView(label(s.name+"   ·   "+s.title,17,light,true));
        body.addView(label(cancel?Words.text(R.string.ui_only_this_timer_will_be_removed_any__148):
           Words.text(R.string.ui_start_padding_60)+ch.pre+Words.text(R.string.ui_min_end_padding_149)+ch.post+Words.text(R.string.ui_min_150)+priority(ch.pri)+"   ·   "+configLabel(ch.config),15,muted,false));
        action(Words.text(R.string.ui_cancel_94),back).requestFocus();
        action(what+Words.text(R.string.ui_on_tvheadend_151),()->{
            if(working)return;
            working=true;Server src=server;
            panel("saving","TVHeadend",Words.text(R.string.ui_checking_timer_152),640);
            pool.execute(()->{
                try{
                    String message=src.modify(s,ch,cancel);
                    ui.post(()->{
                        working=false;if(isDestroyed())return;
                        note(message);refreshData();library(!cancel&&s.on()?2:1,this::menu);
                    });
                }catch(Exception e){ui.post(()->{
                    working=false;if(isDestroyed())return;
                    previous=this::menu;panel("errorNotice",Words.text(R.string.ui_change_not_confirmed_109),error(e),780);
                    action(Words.text(R.string.ui_check_scheduled_recordings_153),()->library(1,this::menu)).requestFocus();
                });}
            });
        });
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    PanelPaint grad(int first,int last,int radius){return new PanelPaint(u(radius),first,last);}
    void full(){
        getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)schedulePanelExpiry();else ui.removeCallbacks(panelExpiry);
        if(!focused){cancelLeft();backKeyPage=null;}
        if(focused&&firstFocus){firstFocus=false;BootReceiver.mark("JusTVH im Vordergrund");}
        if(focused){full();if(launchPending&&prefs!=null)resumeLaunch();}
    }
    private boolean launchPending=true,startingLive,screenOff;
    private boolean firstFocus=true, traceLive=true;
    private Runnable startRetry;
    private int bootCount(){
        try{return android.provider.Settings.Global.getInt(getContentResolver(),android.provider.Settings.Global.BOOT_COUNT,-1);}
        catch(RuntimeException ignored){return -1;}
    }
    private final BroadcastReceiver powerState=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(Intent.ACTION_SCREEN_OFF.equals(intent.getAction()))screenOff=true;
            else if(Intent.ACTION_SCREEN_ON.equals(intent.getAction())&&screenOff){
                screenOff=false;traceLive=true;BootReceiver.mark("Bildschirm eingeschaltet");
                if(!working&&!nativeAway&&!startingLive&&prefs.contains("connection")){
                    launchPending=true;
                    if(active&&hasWindowFocus())resumeLaunch();
                }
            }
        }
    };
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        updateLayoutScale();
    }
    @Override public void onCreate(Bundle b){
        // Menus, setup fields and the guide never form part of a new live session.
        super.onCreate(null);
        updateLayoutScale();
        boolean boot=getIntent().getBooleanExtra("justvh_boot",false);
        if(zidooDevice&&b!=null){
            restoreList=Startup.externalReturn(b.getBoolean("nativeHandoff"),b.getInt("handoffBoot",-1),bootCount(),boot);
            restoreArchive=restoreList&&b.getBoolean("nativeRecording");
        }
        BootReceiver.mainSeen=true;
        BootReceiver.mark(boot?"JusTVH interner Autostart":"JusTVH normaler Aufruf");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        full();
        root=new FrameLayout(this);root.setBackground(grad(0xff333539,0xff0a0b0d,0));
        screen=new FrameLayout(this);layer=new FrameLayout(this);
        root.addView(screen);root.addView(layer);setContentView(root);
        prefs=getSharedPreferences("private",MODE_PRIVATE);applyLanguage();BootReceiver.sync(this);
        logos=new Logos(this);
        colors();loadPlayer();numberMode=prefs.getInt("numberMode",0);
        IntentFilter power=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        power.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(powerState,power);
        if(Build.VERSION.SDK_INT>=36)removeSystemBack=SystemBack.attach(this);
    }
    @Override protected void onRestoreInstanceState(Bundle ignored){
        // Android may call this even after super.onCreate(null).
        super.onRestoreInstanceState(new Bundle());
    }
    private void stopStartup(){
        startingLive=false;
        if(startRetry!=null){ui.removeCallbacks(startRetry);startRetry=null;}
        cancelBootNetwork();
        formId++;
    }
    private void resumeLaunch(){
        if(!active||!launchPending||working||nativeAway||isFinishing()||isDestroyed())return;
        launchPending=false;screenOff=false;
        stopStartup();
        getIntent().removeExtra("justvh_boot");
        if(server!=null){
            stopPlayback();stopRows();flushHistory();
            cancelRefresh();ui.removeCallbacks(alarmTick);
            online=null;movie=null;resumeMs=0;pausedByUser=false;
            closeSmartPopup();
        }
        clear();
        startingLive=true;
        loadSaved(0);
    }
    private void loadSaved(int attempt){
        final int token=++formId;
        pool.execute(()->{
            ZidooCodecs detected=zidooDevice&&attempt==0?ZidooCodecs.scan():null;
            try{
                JSONObject config=Vault.load(prefs);
                ui.post(()->{
                    if(token!=formId||!active||!startingLive||isDestroyed()||isFinishing())return;
                    if(detected!=null)configureZidoo(detected);
                    saved=config;
                    if(saved==null){stopStartup();firstLanguage();}
                    else waitBootNetwork(saved);
                });
            }catch(Exception e){
                ui.post(()->{
                    if(token!=formId||!active||!startingLive||isDestroyed()||isFinishing())return;
                    if(detected!=null)configureZidoo(detected);
                    startProblem(Words.text(R.string.ui_could_not_read_saved_data_it_will_be_154),
                        attempt<3?Startup.retrySeconds(attempt):0,()->loadSaved(attempt+1));
                });
            }
        });
    }
    private void startProblem(String why,int seconds,Runnable retry){
        cancelBootNetwork();
        if(startRetry!=null)ui.removeCallbacks(startRetry);
        panel("startProblem","TVHeadend",why+(seconds>0?"\n"+Words.text(R.string.start_retry)+" "+seconds+" s":""),680);
        int token=++formId;
        startRetry=()->{
            if(token!=formId||!active||!startingLive||isFinishing()||isDestroyed())return;
            ui.removeCallbacks(startRetry);startRetry=null;
            formId++;retry.run();
        };
        action(Words.text(R.string.ui_try_again_220),startRetry).requestFocus();
        action(Words.text(R.string.ui_back_to_settings_187),()->setup(""));
        if(seconds>0)ui.postDelayed(startRetry,seconds*1000L);
    }
    private android.net.ConnectivityManager.NetworkCallback bootNetwork;
    private void cancelBootNetwork(){
        if(bootNetwork==null)return;
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        try{cm.unregisterNetworkCallback(bootNetwork);}catch(RuntimeException ignored){}
        bootNetwork=null;
    }
    private void waitBootNetwork(JSONObject data){
        if(traceLive)BootReceiver.mark("Konfiguration geladen");
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(cm==null||cm.getActiveNetwork()!=null){connect(data,true);return;}
        panel("loading","TVHeadend",Words.text(R.string.boot_wait_network),555);
        action(Words.text(R.string.ui_back_to_settings_187),()->setup(""));
        final int token=++formId;
        // A LAN-only TVHeadend may be reachable even without a default Internet route.
        Runnable tryLan=()->{
            if(token!=formId||!active||!startingLive||isDestroyed()||isFinishing())return;
            cancelBootNetwork();
            if(startRetry!=null)ui.removeCallbacks(startRetry);
            startRetry=null;connect(data,true);
        };
        bootNetwork=new android.net.ConnectivityManager.NetworkCallback(){
            @Override public void onAvailable(android.net.Network network){ui.post(tryLan);}
        };
        try{
            cm.registerDefaultNetworkCallback(bootNetwork);
            startRetry=tryLan;ui.postDelayed(tryLan,3000);
        }catch(RuntimeException e){tryLan.run();}
    }
    private void acknowledgeLiveStart(){
        // Single opt-in installation acknowledgement. No channel names, URLs or player logs.
        String probe=getIntent().getStringExtra("justvh_check");
        if(probe==null||!probe.matches("[0-9a-f]{24}"))return;
        if(!miTv){
            getIntent().removeExtra("justvh_check");
            android.util.Log.i("JusTVH","LIVE_OK "+probe);return;
        }
        int stamp=epoch;
        // A crash immediately after the first frame must not pass the update check.
        // Leave the probe available for a fresh ready() after a reconnect.
        ui.postDelayed(()->confirmLiveStart(probe,stamp,10),5000);
    }
    private void confirmLiveStart(String probe,int stamp,int remaining){
        if(!Startup.confirmVideo(active,movie==null,loading(),stableSince,epoch,stamp)||
                isFinishing()||isDestroyed()||!probe.equals(getIntent().getStringExtra("justvh_check")))return;
        if((exo!=null&&exo.isPlaying())||(vlc!=null&&vlc.isPlaying())){
            getIntent().removeExtra("justvh_check");
            liveMark("live_confirmed");
            android.util.Log.i("JusTVH","LIVE_OK "+probe);
        }else if(remaining>0){
            ui.postDelayed(()->confirmLiveStart(probe,stamp,remaining-1),1000);
        }
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        if(working||nativeAway||!prefs.contains("connection"))return;
        if(startingLive&&!page.equals("startProblem"))return;
        restoreList=restoreArchive=false;
        if(active&&server!=null&&movie==null&&video()&&!useNativePlayer){
            if(stableSince>0){acknowledgeLiveStart();clear();return;}
            if(loading())return;
        }
        // A singleTask activity may still contain an unsaved setup draft.
        // Reload the committed connection, never the form contents.
        launchPending=true;
        resumeLaunch();
    }
    String newSmartToken(){
        final String alphabet="ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
        java.security.SecureRandom random=new java.security.SecureRandom();StringBuilder token=new StringBuilder(34);
        for(int i=0;i<34;i++)token.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return token.toString();
    }
    String smartToken(){return smartToken(false);}
    String smartToken(boolean rotate){
        try{
            if(!rotate){
                JSONObject stored=Vault.load(prefs,"eventsAuth");
                if(stored!=null){
                    String token=stored.getString("token");
                    if(token.isEmpty())throw new IllegalStateException();
                    return token;
                }
            }
            String token=rotate?"":prefs.getString("smartToken","");
            if(token.isEmpty())token=newSmartToken();
            Vault.store(prefs.edit().remove("smartToken"),new JSONObject().put("token",token),"eventsAuth");
            return token;
        }catch(Exception unavailable){
            note(Words.text(R.string.ui_could_not_save_encrypted_connection__196));
            return "";
        }
    }
    Bitmap qrBitmap(String token){
        boolean[][] modules=TokenQr.encode(token);int scale=12,side=(modules.length+8)*scale;
        Bitmap bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.WHITE);Paint paint=new Paint();paint.setColor(Color.BLACK);
        for(int y=0;y<modules.length;y++)for(int x=0;x<modules.length;x++)if(modules[y][x])canvas.drawRect((x+4)*scale,(y+4)*scale,(x+5)*scale,(y+5)*scale,paint);
        return bitmap;
    }
    private android.app.AlertDialog.Builder dialogBuilder(){
        return new android.app.AlertDialog.Builder(this,day?android.R.style.Theme_Material_Light_Dialog_Alert:
            android.R.style.Theme_Material_Dialog_Alert);
    }
    private void styleDialogControl(TextView view){
        view.setTextColor(light);
        view.setDefaultFocusHighlightEnabled(false);
        android.graphics.drawable.StateListDrawable bg=new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed},rowPaint(RowTone.ACTIVE));
        bg.addState(new int[]{android.R.attr.state_focused},rowPaint(RowTone.FOCUS));
        bg.addState(new int[]{},rowPaint(RowTone.BUTTON));
        view.setBackground(bg);
    }
    private void showStyledDialog(android.app.AlertDialog dialog){
        dialog.show();
        for(int id:new int[]{DialogInterface.BUTTON_NEGATIVE,DialogInterface.BUTTON_NEUTRAL,DialogInterface.BUTTON_POSITIVE}){
            Button b=dialog.getButton(id);
            if(b!=null && b.getVisibility()==View.VISIBLE){
                b.setStateListAnimator(null);
                b.setElevation(0f);
                styleDialogControl(b);
                b.setPadding(u(12),0,u(12),0);
            }
        }
    }
    void showTokenQr(){
        String token=smartToken();if(token.isEmpty())return;
        Bitmap bitmap=qrBitmap(token);
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER);content.setPadding(u(16),u(12),u(16),u(12));
        ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.FIT_CENTER);content.addView(image,new LinearLayout.LayoutParams(u(280),u(280)));
        TextView text=new TextView(this);text.setText(Words.text(R.string.ui_scan_with_your_phone_press_back_to_c_155));text.setGravity(Gravity.CENTER);text.setTextColor(light);content.addView(text);
        android.app.AlertDialog dialog=dialogBuilder().setTitle(Words.text(R.string.ui_justvh_access_token_156)).setView(content).create();dialog.setCanceledOnTouchOutside(false);
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }
    void copySmartToken(){
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        String token=smartToken();if(token.isEmpty())return;
        if(clipboard!=null){
            ClipData clip=ClipData.newPlainText("JusTVH Token",token);
            android.os.PersistableBundle extras=new android.os.PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(extras);
            clipboard.setPrimaryClip(clip);note(Words.text(R.string.ui_token_copied_157));}
    }
    void rotateSmartToken(){
        showStyledDialog(dialogBuilder().setTitle(Words.text(R.string.ui_generate_a_new_token_158)).setMessage(Words.text(R.string.ui_the_old_token_will_stop_working_upda_159)).setNegativeButton(Words.text(R.string.ui_cancel_94),null).setPositiveButton(Words.text(R.string.ui_generate_new_token_160),(dialog,which)->{if(smartToken(true).isEmpty())return;syncSmart();submenu(0);showTokenQr();}).create());
    }
    void nodeRedAuth(){
        JSONObject old=new JSONObject();
        try{JSONObject stored=Vault.load(prefs,"nodeRedAuth");if(stored!=null)old=stored;}catch(Exception ignored){}
        LinearLayout form=group(false);form.setPadding(u(24),u(8),u(24),u(8));
        EditText host=new EditText(this),user=new EditText(this),pass=new EditText(this);
        host.setSingleLine(true);host.setHint("Node-RED IPv4");host.setText(old.optString("host",""));
        user.setSingleLine(true);user.setHint(Words.text(R.string.ui_username_170));user.setText(old.optString("user",""));
        pass.setSingleLine(true);pass.setHint(Words.text(R.string.ui_password_171));pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);pass.setText(old.optString("pass",""));
        TextWatcher resetPassword=new TextWatcher(){
            public void afterTextChanged(Editable e){pass.setText("");}
            public void beforeTextChanged(CharSequence t,int a,int b,int c){}
            public void onTextChanged(CharSequence t,int a,int b,int c){}
        };
        host.addTextChangedListener(resetPassword);user.addTextChangedListener(resetPassword);
        for(EditText input:new EditText[]{host,user,pass}){
            styleDialogControl(input);
            input.setHintTextColor(muted);
            input.setPadding(u(12),u(6),u(12),u(6));
            input.setMinHeight(u(40));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.bottomMargin=u(6);form.addView(input,lp);
        }
        android.app.AlertDialog d=dialogBuilder().setTitle("Node-RED · Basic Auth").setView(form)
            .setNegativeButton(android.R.string.cancel,null).setNeutralButton(Words.text(R.string.ui_reset_86),(a,b)->prefs.edit().remove("nodeRedAuth").apply())
            .setPositiveButton(android.R.string.ok,null).create();
        if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        showStyledDialog(d);d.getButton(-1).setOnClickListener(v->{
            String h=host.getText().toString().trim(),usr=user.getText().toString().trim(),pw=pass.getText().toString();
            if(!SmartAction.validAuthHost(h)){host.setError(Words.text(R.string.node_lan_required));return;}
            if(usr.isEmpty()||usr.contains(":")||pw.isEmpty()){user.setError(Words.text(R.string.node_account_required));return;}
            try{Vault.store(prefs.edit(),new JSONObject().put("host",h).put("user",usr).put("pass",pw),"nodeRedAuth");d.dismiss();}
            catch(Exception ex){pass.setError(Words.text(R.string.ui_could_not_save_encrypted_connection__196));}
        });
    }
    void tokenAction(String name,Runnable action){
        action(name,action);
    }
    LibVLC smartLib;
    MediaPlayer smartPlayer;
    TextView smartCountdown;
    double smartHint;
    double smartAppliedRatio;
    long smartDeadline;
    final Runnable hideSmart=this::closeSmartPopup;
    final Runnable smartTick=this::updateSmartPopup;
    final Runnable smartGeometry=this::refreshSmartGeometry;
    void refreshSmartGeometry(){
        if(smartPopup==null||smartPlayer==null)return;
        if(smartHint>0){fitSmartVideo(smartHint);return;}
        try{
            Media.VideoTrack track=smartPlayer.getCurrentVideoTrack();
            if(track!=null){
                boolean rotated=track.orientation>=Media.VideoTrack.Orientation.LeftTop
                                &&track.orientation<=Media.VideoTrack.Orientation.RightBottom;
                fitSmartVideo(CameraFit.fromTrack(track.width,track.height,track.sarNum,track.sarDen,rotated));
            }
        }catch(RuntimeException ignored){}
    }
    void fitSmartVideo(double ratio){
        if(smartPopup==null||smartPlayer==null||!CameraFit.valid(ratio))return;
        smartPopup.aspect(ratio);
        if(Math.abs(ratio-smartAppliedRatio)<0.000001)return;
        try{
            // The parent has the target ratio. Do not fit a second letterbox inside it.
            smartPlayer.setVideoScale(MediaPlayer.ScaleType.SURFACE_FILL);
            smartAppliedRatio=ratio;
        }catch(RuntimeException ignored){}
    }
    void updateSmartPopup(){
        if(smartPopup==null)return;
        long remaining=smartDeadline-SystemClock.elapsedRealtime();
        if(remaining<=0){closeSmartPopup();return;}
        if(smartCountdown!=null)smartCountdown.setText(Words.format(R.string.seconds_left,(remaining+999)/1000));
        if(smartHint==0&&smartAppliedRatio==0)refreshSmartGeometry();
        ui.postDelayed(smartTick,Math.min(remaining,1000));
    }
    private static final ReleaseQueue videoReleases=new ReleaseQueue(workers(1),SystemClock::elapsedRealtime);
    private long exoCooldown;
    private int vlcId;
    private VlcLive vlcLive;
    private final Runnable vlcCheck=this::checkVlc;
    private void scheduleVlcCheck(){
        ui.removeCallbacks(vlcCheck);
        long delay=vlcLive.delay(SystemClock.elapsedRealtime());
        if(delay>=0)ui.postDelayed(vlcCheck,delay);
    }
    private void checkVlc(){
        if(vlcLive==null||vlcId!=epoch||vlc==null||!active||movie!=null||isFinishing()||isDestroyed())return;
        int displayed=0;
        if(vlcLive.sample()){
            try{
                org.videolan.libvlc.interfaces.IMedia item=vlc.getMedia();
                if(item!=null)try{
                    org.videolan.libvlc.interfaces.IMedia.Stats stats=item.getStats();
                    if(stats!=null)displayed=stats.displayedPictures;
                }finally{item.release();}
            }catch(RuntimeException|LinkageError ignored){}
        }
        VlcLive.Result result=vlcLive.check(SystemClock.elapsedRealtime(),displayed);
        if(result==VlcLive.Result.WAIT){scheduleVlcCheck();return;}
        if(result==VlcLive.Result.LOST){
            liveMark("vlc_lost");
            failure(vlcId,Words.text(R.string.ui_libvlc_stream_unavailable_check_chan_232),Playback.Fault.PLAYER);
            return;
        }
        liveMark(result==VlcLive.Result.READY?"vlc_frame":"vlc_stable_output");
        videoOutput(vlcId);
    }
    private static void finishVlc(MediaPlayer player,int id){
        String tag=BUILD_MARK+"vlc_"+id+"_";
        long start=SystemClock.elapsedRealtime();
        BootReceiver.mark(tag+"stop_begin");
        try{player.stop();}catch(RuntimeException|LinkageError ignored){BootReceiver.mark(tag+"stop_error");}
        long stopped=SystemClock.elapsedRealtime();
        BootReceiver.mark(tag+"stop_"+(stopped-start));
        try{player.release();}catch(RuntimeException|LinkageError ignored){BootReceiver.mark(tag+"release_error");}
        BootReceiver.mark(tag+"release_"+(SystemClock.elapsedRealtime()-stopped));
    }
    private void retireVlc(MediaPlayer player){
        if(player==null)return;
        if(!miTv){disposeVlc(player);return;}
        final int id=vlcId;
        long start=SystemClock.elapsedRealtime();
        try{
            player.setEventListener(null);
            player.detachViews();
        }catch(RuntimeException|LinkageError failure){
            liveMark("vlc_"+id+"_detach_error");
            disposeVlc(player);
            return;
        }
        liveMark("vlc_"+id+"_detach_"+(SystemClock.elapsedRealtime()-start));
        videoReleases.submit(()->finishVlc(player,id));
    }
    private static void disposeVlc(MediaPlayer player){
        if(player==null)return;
        try{player.setEventListener(null);}catch(RuntimeException ignored){}
        try{player.stop();}catch(RuntimeException ignored){}
        try{player.detachViews();}catch(RuntimeException ignored){}
        try{player.release();}catch(RuntimeException ignored){}
    }
    void releaseSmartPlayer(){
        MediaPlayer p=smartPlayer;smartPlayer=null;smartAppliedRatio=0;smartHint=0;ui.removeCallbacks(smartGeometry);
        disposeVlc(p);
        LibVLC l=smartLib;smartLib=null;if(l!=null)try{l.release();}catch(RuntimeException ignored){}
    }
    void closeSmartPopup(){resetSmartActions();ui.removeCallbacks(hideSmart);ui.removeCallbacks(smartTick);ui.removeCallbacks(smartGeometry);smartCountdown=null;releaseSmartPlayer();if(smartPopup!=null){smartPopup.animate().cancel();root.removeView(smartPopup);smartPopup=null;schedulePanelExpiry();}}
    void stopSmart(){if(smart!=null){smart.close();smart=null;}closeSmartPopup();}
    void syncSmart(){stopSmart();if(!active||!flag("smartEnabled"))return;
        String token=smartToken();if(token.isEmpty())return;
        smart=new SmartEvents(token,new SmartEvents.Sink(){
            @Override public void accept(SmartEvents source,SmartEvents.Event event){
                ui.post(()->{
                    if(!active||smart!=source||!flag("smartEnabled"))return;
                    if(event.v2&&!"popup".equals(event.kind))updateSmartV2(event);
                    else if("status_update".equals(event.kind)&&!event.scope.isEmpty())updateSmartStatus(event);
                    else showSmart(event);
                });
            }
            @Override public void failed(SmartEvents source){
                ui.post(()->{
                    if(!active||smart!=source)return;
                    smart=null;
                    BootReceiver.mark(BUILD_MARK+"bind_failed");
                    note(Words.text(R.string.event_bind_failed));
                });
            }
        });
        smart.start();
    }
    View smartIcon(String icon,int tint){
        if(!java.util.Arrays.asList("doorbell","door","laundry","water","alarm","garage","dishwasher","thermometer","battery","car","package","weather","light","energy","server","info").contains(icon))return null;
        return new View(this){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path=new Path();
            {
                p.setColor(tint);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
                switch(icon){
                    case "doorbell":path.moveTo(4,17);path.lineTo(6,14);path.lineTo(6,9);path.cubicTo(6,2,18,2,18,9);path.lineTo(18,14);path.lineTo(20,17);path.close();break;
                    case "water":path.moveTo(12,2);path.cubicTo(9,7,5,11,5,15);path.cubicTo(5,24,19,24,19,15);path.cubicTo(19,11,15,7,12,2);path.close();break;
                    case "alarm":path.moveTo(12,3);path.lineTo(22,21);path.lineTo(2,21);path.close();break;
                    case "garage":path.moveTo(2,10);path.lineTo(12,3);path.lineTo(22,10);path.lineTo(22,21);path.lineTo(2,21);path.close();break;
                    case "battery":path.moveTo(12,8);path.lineTo(8,12);path.lineTo(13,12);path.lineTo(10,16);break;
                    case "car":path.moveTo(4,10);path.lineTo(7,5);path.lineTo(17,5);path.lineTo(20,10);path.lineTo(22,12);path.lineTo(22,18);path.lineTo(2,18);path.lineTo(2,12);path.close();break;
                    case "package":path.moveTo(12,2);path.lineTo(22,7);path.lineTo(22,17);path.lineTo(12,22);path.lineTo(2,17);path.lineTo(2,7);path.close();break;
                    case "light":path.moveTo(8,16);path.cubicTo(0,7,7,2,12,2);path.cubicTo(17,2,24,7,16,16);path.close();break;
                    case "energy":path.moveTo(13,2);path.lineTo(4,14);path.lineTo(11,14);path.lineTo(10,22);path.lineTo(20,10);path.lineTo(13,10);path.close();break;
                }
            }
            @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/24f,getHeight()/24f);
                if(!path.isEmpty())c.drawPath(path,p);
                switch(icon){
                    case "doorbell":c.drawArc(9,17,15,22,0,180,false,p);c.drawLine(12,2,12,4,p);break;
                    case "door":c.drawRect(5,3,19,21,p);c.drawCircle(15,12,0.8f,p);break;
                    case "laundry":c.drawRoundRect(4,2,20,22,2,2,p);c.drawLine(4,7,20,7,p);c.drawCircle(12,14,5,p);c.drawLine(7,4.5f,9,4.5f,p);break;
                    case "alarm":c.drawLine(12,9,12,14,p);c.drawCircle(12,17,0.6f,p);break;
                    case "garage":c.drawRect(6,11,18,21,p);c.drawLine(6,15,18,15,p);c.drawLine(6,18,18,18,p);break;
                    case "dishwasher":c.drawRoundRect(4,2,20,22,2,2,p);c.drawLine(4,7,20,7,p);c.drawArc(7,9,17,19,0,180,false,p);c.drawLine(6,14,18,14,p);break;
                    case "thermometer":c.drawRoundRect(10,2,14,16,2,2,p);c.drawCircle(12,18,4,p);c.drawLine(12,7,12,17,p);break;
                    case "battery":c.drawRoundRect(2,6,20,18,2,2,p);c.drawLine(22,10,22,14,p);break;
                    case "car":c.drawLine(4,10,20,10,p);c.drawLine(5,18,5,21,p);c.drawLine(19,18,19,21,p);break;
                    case "package":c.drawLine(2,7,12,12,p);c.drawLine(22,7,12,12,p);c.drawLine(12,12,12,22,p);c.drawLine(7,4.5f,17,9.5f,p);break;
                    case "weather":c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine((float)(12+7*Math.cos(a)),(float)(12+7*Math.sin(a)),(float)(12+10*Math.cos(a)),(float)(12+10*Math.sin(a)),p);}break;
                    case "light":c.drawLine(9,19,15,19,p);c.drawLine(10,22,14,22,p);break;
                    case "server":c.drawRoundRect(3,3,21,11,2,2,p);c.drawRoundRect(3,13,21,21,2,2,p);c.drawCircle(6,7,1,p);c.drawCircle(6,17,1,p);c.drawLine(10,7,18,7,p);c.drawLine(10,17,18,17,p);break;
                    case "info":c.drawCircle(12,12,10,p);c.drawCircle(12,7,0.8f,p);c.drawLine(12,11,12,17,p);break;
                }c.restore();
            }
        };
    }
    // Direction selects. A separate second OK is opt-in for API v2.
    SmartEvents.Event smartEvent;
    TextView smartStatus,smartActionHint,smartMessage;
    LinearLayout smartActionRow,smartActionArea;
    final ArrayList<SmartButton> smartActionViews=new ArrayList<>();
    final ArrayList<SmartAction.Choice> smartChoices=new ArrayList<>();
    int smartChoice=-1,smartArmed=-1,smartActionKey=-1;
    SmartEvents.Event smartActionKeyOwner;
    boolean smartActionUsed;
    private final ThreadPoolExecutor actionPool=new ThreadPoolExecutor(1,1,20,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(1));
    { actionPool.allowCoreThreadTimeOut(true); }
    private SmartAction.Permit permit;
    private void revokeAction(){
        if(permit!=null){permit.cancel();permit=null;}
        actionPool.getQueue().clear();
    }
    void resetSmartActions(){
        revokeAction();
        smartActionKeyOwner=null;smartEvent=null;smartStatus=null;smartActionHint=null;smartMessage=null;smartActionRow=null;smartActionArea=null;
        smartActionViews.clear();smartChoices.clear();smartChoice=-1;smartArmed=-1;smartActionUsed=false;
        // Keep the captured key until release: it must never leak to TV controls.
    }
    TextView smartMultiline(String value,int size,int color){
        TextView t=txt(value,size,color,false);t.setSingleLine(false);t.setMaxLines(3);return t;
    }
    void smartStatusText(String raw){
        boolean old=SmartAction.cachedGate(raw);
        String label=SmartAction.displayStatus(raw);
        smartStatus.setText(label);
        smartStatus.setContentDescription(raw);
        smartStatus.setVisibility(label.isEmpty()?View.GONE:View.VISIBLE);
        android.graphics.drawable.Drawable clock=null;
        if(old){
            clock=new android.graphics.drawable.Drawable(){
                final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override public void draw(Canvas c){
                    float r=getBounds().width()/2f;
                    p.setColor(muted);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1f,r*.18f));
                    p.setStrokeCap(Paint.Cap.ROUND);
                    c.drawCircle(r,r,r*.86f,p);c.drawLine(r,r,r,r*.5f,p);c.drawLine(r,r,r*1.35f,r*1.18f,p);
                }
                @Override public void setAlpha(int a){p.setAlpha(a);}
                @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
                @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
            };
            clock.setBounds(0,0,u(15),u(15));
        }
        smartStatus.setCompoundDrawablePadding(u(5));
        smartStatus.setCompoundDrawables(clock,null,null,null);
    }
    // Focus is owned by the popup key handler. A ring never arms a command.
    final class SmartButton extends LinearLayout {
        final TextView label;
        final View glyph;
        int ink;
        SmartButton(SmartAction.Choice choice){
            super(MainActivity.this);
            setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(false);setMinimumHeight(u(36));setPadding(u(10),u(5),u(10),u(5));
            setElevation(0);setContentDescription(choice.label);
            glyph=new View(MainActivity.this){
                final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c){
                    c.save();c.scale(getWidth()/24f,getHeight()/24f);
                    p.setColor(ink);p.setStrokeWidth(1.9f);p.setStyle(Paint.Style.STROKE);
                    p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                    if(choice.id.startsWith("gate_")){
                        for(int x=2;x<=22;x+=5)c.drawLine(x,5,x,20,p);
                        c.drawLine(2,8,22,8,p);c.drawLine(2,17,22,17,p);
                    }else if(choice.id.equals("house_open")||choice.id.equals("pforte_open")){
                        c.drawLine(2,21,22,21,p);c.drawRect(5,3,19,21,p);
                        c.drawLine(6,4,14,7,p);c.drawLine(14,7,14,20,p);c.drawPoint(11,14,p);
                    }else{
                        c.drawLine(4,12,20,12,p);c.drawLine(13,5,20,12,p);c.drawLine(13,19,20,12,p);
                    }
                    c.restore();
                }
            };
            addView(glyph,new LinearLayout.LayoutParams(u(20),u(20)));
            label=txt(choice.label,14,Color.WHITE,true);label.setSingleLine(false);
            label.setMaxLines(2);label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setPadding(u(7),u(1),u(5),u(1));
            addView(label,new LinearLayout.LayoutParams(0,-2,1));
        }
        void style(boolean selected,boolean armed,boolean used){
            selected=selected&&!used;armed=armed&&selected;
            int state=selected?RowTone.FOCUS:RowTone.BUTTON;
            PanelPaint surface=armed?grad(0xff90601d,0xff704a17,RowTone.RADIUS):
                new PanelPaint(u(RowTone.RADIUS),RowTone.color(day,state));
            int stroke=armed?0xffffd27a:selected?RowTone.edge(day):day?0xff9bb6d0:0xff465d76;
            surface.border(Math.max(1f,scaled(selected?1.6f:1f)),stroke);
            ink=armed?Color.WHITE:light;
            setBackground(surface);label.setTextColor(ink);glyph.invalidate();
            setSelected(selected);setEnabled(!used);setAlpha(used?.55f:1f);
        }
    }
    void smartAddControls(CameraPopup box,SmartEvents.Event event){
        smartEvent=event;
        smartStatus=smartMultiline("",15,muted);smartStatusText("gate_completion".equals(event.kind)?"":event.status);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=u(9);box.addView(smartStatus,sp);
        smartStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        smartActionArea=group(false);LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,-2);ap.topMargin=u(10);box.addView(smartActionArea,ap);
        smartRebuildActions(event);
    }
    void smartRebuildActions(SmartEvents.Event event){
        revokeAction();
        if(smartActionArea==null)return;
        smartActionArea.removeAllViews();smartActionViews.clear();smartChoices.clear();smartChoice=smartArmed=-1;smartActionUsed=false;smartActionRow=null;smartActionHint=null;
        smartActionArea.setVisibility(event.actions.isEmpty()?View.GONE:View.VISIBLE);
        if(event.actions.isEmpty())return;
        ui.removeCallbacks(longPress);holdKey=0;held=false;ui.removeCallbacks(toggleLong);togglePressPage=null;toggleHeld=false;ui.removeCallbacks(rightLong);rightPage=null;rightHeld=false;
        smartActionRow=group(false);smartChoices.addAll(event.actions);
        for(SmartAction.Choice c:smartChoices){
            SmartButton t=new SmartButton(c);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=smartActionViews.isEmpty()?0:u(6);smartActionRow.addView(t,lp);smartActionViews.add(t);
        }
        smartActionArea.addView(smartActionRow,new LinearLayout.LayoutParams(-1,-2));
        smartActionHint=smartMultiline("",13,muted);smartActionHint.setVisibility(View.GONE);
        smartActionHint.setPadding(u(3),u(6),u(3),u(2));
        smartActionHint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        smartActionArea.addView(smartActionHint,new LinearLayout.LayoutParams(-1,-2));refreshSmartActions();
    }
    private boolean laundryPopup;
    private void setSmartMessage(String raw){
        String text=laundryPopup?LaundryMessage.lines(raw):raw;
        smartMessage.setVisibility(text.isEmpty()?View.GONE:View.VISIBLE);
        if(!laundryPopup||text.isEmpty()){
            smartMessage.setText(text);
            return;
        }
        android.text.SpannableString rows=new android.text.SpannableString(text);
        int end=text.indexOf('\n');
        if(end<0)end=text.length();
        int flags=android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        rows.setSpan(new android.text.style.TypefaceSpan("sans-serif-medium"),0,end,flags);
        rows.setSpan(new android.text.style.AbsoluteSizeSpan(u(16)),0,end,flags);
        rows.setSpan(new android.text.style.ForegroundColorSpan(light),0,end,flags);
        smartMessage.setText(rows);
    }
    void updateSmartV2(SmartEvents.Event event){
        if(smartPopup==null||smartEvent==null||!smartEvent.v2||!SmartAction.matchPopup(smartEvent.popupId,smartEvent.peer,event.popupId,event.peer)||SystemClock.elapsedRealtime()>=smartDeadline)return;
        if("close".equals(event.kind)){closeSmartPopup();return;}
        if(!"update".equals(event.kind))return;
        if(event.hasMessage&&smartMessage!=null)setSmartMessage(event.message);
        if(event.hasStatus&&smartStatus!=null)smartStatusText(event.status);
        event.confirm=SmartAction.confirmation(smartEvent.confirm,event.hasConfirm,event.confirm);
        if(event.hasActions){smartEvent=event;smartRebuildActions(event);}
        else if(smartEvent.confirm!=event.confirm){
            smartEvent.confirm=event.confirm;
            // Do not complete a key press started under a different confirmation policy.
            smartActionKeyOwner=null;smartArmed=-1;refreshSmartActions();
        }
        smartPopup.requestLayout();
    }
    void refreshSmartActions(){
        for(int i=0;i<smartActionViews.size();i++){
            smartActionViews.get(i).style(i==smartChoice,i==smartArmed,smartActionUsed);
        }
        if(smartActionHint!=null&&!smartActionUsed)smartActionHint.setVisibility(View.GONE);
    }
    void updateSmartStatus(SmartEvents.Event event){
        if(smartEvent!=null&&smartStatus!=null&&smartEvent.scope.equals(event.scope)&&smartEvent.peer!=null&&smartEvent.peer.equals(event.peer)){
            if(!"gate_completion".equals(smartEvent.kind))smartStatusText(event.status);
            // A status update means a gate snapshot may have changed. Invalidate
            // gate choices visually; the server also checks the snapshot revision.
            if(!smartActionUsed&&smartActionRow!=null){
                for(int i=smartChoices.size()-1;i>=0;i--)if(smartChoices.get(i).id.startsWith("gate_")){
                    smartActionRow.removeView(smartActionViews.remove(i));smartChoices.remove(i);smartChoice=smartArmed=-1;
                }
                if(smartChoices.isEmpty()){smartActionArea.setVisibility(View.GONE);}
                else refreshSmartActions();
            }
            if(!event.message.isEmpty()){if(!event.stream.isEmpty()||"gate_completion".equals(event.kind))showSmart(event);else smartStatusNotice(event);}
            return;
        }
        if(!event.message.isEmpty()){if(!event.stream.isEmpty()||"gate_completion".equals(event.kind))showSmart(event);else smartStatusNotice(event);}
    }
    void smartStatusNotice(SmartEvents.Event event){
        if(!active||isFinishing()||isDestroyed())return;
        clearNote();
        TextView t=label(event.title+" · "+event.message,16,light,false);
        t.setFocusable(false);t.setMaxWidth(u(820));t.setGravity(Gravity.CENTER);
        t.setPadding(u(14),u(8),u(14),u(8));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        t.setBackground(PanelPaint.panel(day,235,u(RowTone.RADIUS)));t.setElevation(u(14));
        int pos=n("smartPosition",0);
        int gravity=(pos<2?Gravity.TOP:Gravity.BOTTOM)|(pos%2==0?Gravity.END:Gravity.START);
        if(smartPopup!=null)gravity=(pos<2?Gravity.BOTTOM:Gravity.TOP)|(pos%2==0?Gravity.END:Gravity.START);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,gravity);
        lp.setMargins(u(24),u(24),u(24),u(24));transientNote=t;root.addView(t,lp);appear(t);
        ui.postDelayed(removeNote,Math.min(event.seconds,n("smartMax",30))*1000L);
    }
    void sendSmartAction(){
        if(smartEvent==null||smartChoice<0||smartChoice>=smartChoices.size()||smartActionUsed||smartArmed!=smartChoice||SystemClock.elapsedRealtime()>=smartDeadline)return;
        SmartEvents.Event owner=smartEvent;SmartAction.Choice choice=smartChoices.get(smartChoice);
        smartActionUsed=true;smartArmed=-1;refreshSmartActions();
        smartActionHint.setVisibility(View.VISIBLE);smartActionHint.setText(Words.text(R.string.smart_action_sending));
        revokeAction();
        SmartAction.Permit current=new SmartAction.Permit(smartDeadline);
        permit=current;
        actionPool.execute(()->{
            if(!current.valid(SystemClock.elapsedRealtime()))return;
            String basic="";
            try{JSONObject auth=Vault.load(prefs,"nodeRedAuth");if(auth!=null&&SmartAction.fixedBasicTarget(owner.v2,owner.callbackPort,owner.callbackPath))basic=SmartAction.basicFor(owner.peer,auth.optString("host"),auth.optString("user"),auth.optString("pass"));}catch(Exception ignored){}
            int code=SmartAction.send(owner.peer,owner.actionTicket,choice.id,owner.popupId,owner.callbackPort,owner.callbackPath,basic,
                ()->current.valid(SystemClock.elapsedRealtime()));
            ui.post(()->{if(permit==current&&current.valid(SystemClock.elapsedRealtime())&&smartEvent==owner&&smartActionHint!=null){
                if(code==202){closeSmartPopup();return;}
                int text=code==204?R.string.smart_action_test:code==0?R.string.smart_action_uncertain:R.string.smart_action_rejected;
                smartActionHint.setText(code>=400?Words.format(R.string.action_failure,Words.text(text),code):Words.text(text));
            }});
        });
    }
    boolean handleSmartActionKey(KeyEvent e){
        int k=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN,ok=k==23||k==66||k==160;
        boolean nav=k==19||k==20||k==21||k==22;
        if(!nav&&!ok)return false;
        if(!down&&smartActionKey==k){
            SmartEvents.Event owner=smartActionKeyOwner;smartActionKey=-1;smartActionKeyOwner=null;
            if(owner!=null&&smartEvent==owner&&smartPopup!=null&&!e.isCanceled()&&e.getAction()==KeyEvent.ACTION_UP&&!smartActionUsed&&!smartChoices.isEmpty()&&SystemClock.elapsedRealtime()<smartDeadline){
                if(nav){int step=k==19||k==21?-1:1;smartChoice=smartChoice<0?(step<0?smartChoices.size()-1:0):Math.floorMod(smartChoice+step,smartChoices.size());smartArmed=-1;refreshSmartActions();}
                else if(smartChoice>=0){
                    if(owner.confirm&&smartArmed!=smartChoice){
                        smartArmed=smartChoice;refreshSmartActions();
                        smartActionHint.setText(Words.text(R.string.smart_action_confirm));
                        smartActionHint.setVisibility(View.VISIBLE);
                    }else{smartArmed=smartChoice;sendSmartAction();}
                }
            }return true;
        }
        if(smartPopup==null||smartEvent==null||smartChoices.isEmpty())return smartActionKey==k;
        if(down&&e.getRepeatCount()==0){smartActionKey=k;smartActionKeyOwner=smartEvent;}
        // Ignore release from any key which was already down before this popup.
        return true;
    }
    void showSmart(SmartEvents.Event event){
        cancelLeft();closeSmartPopup();
        if(!event.actions.isEmpty()){
            boolean interrupted=holdKey!=0;
            ui.removeCallbacks(longPress);holdKey=0;held=false;ui.removeCallbacks(toggleLong);togglePressPage=null;toggleHeld=false;ui.removeCallbacks(rightLong);rightPage=null;rightHeld=false;
            // An interactive alert can consume OK-up after OK-down stopped the timer.
            if(interrupted&&!fade.active()){
                if(page.equals("info"))armInfo();
                else if(page.equals("channels")||page.equals("groups"))startListTimer();
                else if(page.equals("transport"))armTransport();
                else if(page.equals("digits"))clear();
            }
        }
        int width=root.getWidth()*n("smartWidth",30)/100;if(width<=0)width=u(330);
        CameraPopup box=new CameraPopup(this,width);
        laundryPopup=LaundryMessage.applies(event.icon,event.image!=null,event.stream,!event.actions.isEmpty());
        boolean narrow=width<u(270);
        int inset=laundryPopup?u(LaundryMessage.inset(narrow)):u(12);
        box.setPadding(inset,u(laundryPopup?15:9),inset,u(laundryPopup?14:9));panelSurface(box);
        int tone="critical".equals(event.severity)?(day?0xff9d1625:0xffff9090):"warning".equals(event.severity)?(day?0xff824600:0xffffc56b):light;
        int accent=laundryPopup&&tone==light?RowTone.accent(day):tone;
        LinearLayout header=group(true);
        View symbol=smartIcon(event.icon,laundryPopup?accent:0xffd0d3d8);
        if(symbol!=null){
            int size=u(laundryPopup?23:19);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(size,size);
            ip.setMarginEnd(u(laundryPopup?9:5));header.addView(symbol,ip);
        }
        TextView heading=txt(event.title,laundryPopup&&narrow?15:16,accent,true);
        if(laundryPopup){heading.setPadding(0,0,0,0);heading.setSingleLine(false);heading.setMaxLines(2);}
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(header,new LinearLayout.LayoutParams(-1,-2));
        FrameLayout mediaBox=new FrameLayout(this);
        ImageView preview=event.image==null?null:new ImageView(this);
        int mode=n("smartMode",0);
        Uri uri=mode==0&&!event.stream.isEmpty()?Uri.parse(event.stream):null;
        String scheme=uri==null?null:uri.getScheme();
        boolean isStream=!useNativePlayer&&uri!=null&&uri.getHost()!=null&&("rtsp".equalsIgnoreCase(scheme)
            ||"rtsps".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme));
        double photoRatio=event.image!=null&&event.image.getHeight()>0
            ?(double)event.image.getWidth()/event.image.getHeight():16d/9;
        if(mode!=1&&(preview!=null||isStream)){
            int inner=Math.max(1,width-box.getPaddingLeft()-box.getPaddingRight());
            smartHint=isStream?CameraFit.source(n("smartAspect",0),event.displayRatio):0;
            int slotHeight;
            if(isStream){
                double initial=smartHint>0?smartHint:CameraFit.valid(photoRatio)?photoRatio:16d/9;
                box.stream(mediaBox,initial);
                slotHeight=CameraFit.videoHeight(inner,initial);
            }else{
                box.stream(mediaBox,photoRatio);
                slotHeight=Math.max(1,(int)Math.round(inner/photoRatio));
                if(root.getHeight()>0)slotHeight=Math.max(1,Math.min(slotHeight,root.getHeight()-u(150)));
            }
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,slotHeight);
            mp.topMargin=u(9);mp.bottomMargin=u(9);box.addView(mediaBox,mp);
            if(preview!=null){preview.setImageBitmap(event.image);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);mediaBox.addView(preview,new FrameLayout.LayoutParams(-1,-1));}
        }
        smartMessage=txt("",15,laundryPopup?muted:light,false);
        smartMessage.setSingleLine(false);
        smartMessage.setMaxLines(laundryPopup?LaundryMessage.MAX_LINES:4);
        if(laundryPopup){
            smartMessage.setLineSpacing(u(5),1f);
            smartMessage.setPadding(0,u(12),0,u(1));
        }
        setSmartMessage(event.message);
        box.addView(smartMessage);
        smartAddControls(box,event);
        int pill=RemoteHint.height(this,26);
        LinearLayout footer=group(true);
        footer.addView(new RemoteHint(this,Key.BACK,Words.text(R.string.ui_close_17),pill),new LinearLayout.LayoutParams(-2,pill));
        footer.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        smartCountdown=txt("",13,light,false);
        smartCountdown.setGravity(Gravity.CENTER);
        smartCountdown.setPadding(0,0,0,0);
        smartCountdown.setBackground(grad(badgeColor(),badgeColor(),26));
        footer.addView(smartCountdown,new LinearLayout.LayoutParams(u(58),pill));
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);fp.topMargin=u(laundryPopup?15:6);box.addView(footer,fp);
        box.setFocusable(false);box.setClickable(false);box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int pos=n("smartPosition",0);int gravity=(pos<2?Gravity.TOP:Gravity.BOTTOM)|(pos%2==0?Gravity.END:Gravity.START);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(isStream?-2:width,-2,gravity);lp.setMargins(u(24),u(24),u(24),u(24));root.addView(box,lp);smartPopup=box;
        appear(box);
        smartDeadline=SystemClock.elapsedRealtime()+Math.min(event.seconds,n("smartMax",30))*1000L;
        updateSmartPopup();
        if(isStream){
            VLCVideoLayout view=new VLCVideoLayout(this);
            mediaBox.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            Runnable fallback=()->{
                releaseSmartPlayer();
                mediaBox.removeView(view);
                if(preview!=null){box.aspect(photoRatio);preview.setVisibility(View.VISIBLE);}
                else mediaBox.setVisibility(View.GONE);
            };
            try{
                smartLib=new LibVLC(this,new ArrayList<String>());
                MediaPlayer current=new MediaPlayer(smartLib);smartPlayer=current;
                current.setUseOrientationFromBounds(true);
                current.attachViews(view,null,false,false);
                view.addOnLayoutChangeListener((v,left,top,right,bottom,ol,ot,orr,ob)->{
                    if(smartPlayer==current&&right>left&&bottom>top
                        &&(right-left!=orr-ol||bottom-top!=ob-ot)){
                        try{current.updateVideoSurfaces();}catch(RuntimeException ignored){}
                    }
                });
                current.setEventListener(e->{
                    boolean output=e.type==MediaPlayer.Event.Vout&&e.getVoutCount()>0;
                    if(e.type==MediaPlayer.Event.Playing||output||e.type==MediaPlayer.Event.ESSelected)ui.post(()->{
                        if(smartPlayer!=current)return;
                        if(output&&preview!=null)preview.setVisibility(View.INVISIBLE);
                        refreshSmartGeometry();
                        if(smartHint==0&&smartAppliedRatio==0){
                            ui.removeCallbacks(smartGeometry);ui.postDelayed(smartGeometry,150);
                        }
                    });
                    if(e.type==MediaPlayer.Event.EncounteredError||e.type==MediaPlayer.Event.EndReached)ui.post(()->{
                        if(smartPlayer!=current)return;
                        fallback.run();
                    });
                });
                Media media=new Media(smartLib,uri);try{media.addOption(":network-caching=300");media.setHWDecoderEnabled(true,false);media.addOption(":no-spu");if(!flag("smartAudio")||Boolean.FALSE.equals(event.audio))media.addOption(":no-audio");current.setMedia(media);}finally{media.release();}current.play();
            }catch(RuntimeException|LinkageError ex){fallback.run();}
        }
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(logos==null)return;
        if(miTv)liveMark("trim_"+level);
        if(!active||level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){
            completedCache=upcomingCache=null;
            if(movie==null&&video()){
                recordings=new ArrayList<>();scheduleList=new ArrayList<>();
                archiveReturn=scheduleReturn=null;
            }
        }
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN||!active){
            logos.trim(true);gridCache.clear();
        }else if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){
            logos.trim(false);
        }
    }
    @Override public void onStart(){
        super.onStart();active=true;restartAutoRead();
        if(launchPending&&!working&&!nativeAway){
            syncSmart();resumeLaunch();return;
        }
        if(server!=null&&localKey!=null){
            for(Show alarm:new ArrayList<>(alarms))if(alarm.start<=Show.now())removeAlarm(alarm);
            armAlarms();
            if(page.equals("grid")||page.equals("gridDrop"))drawGrid();
            if(page.equals("alarms"))alarmList();
        }
        syncSmart();
        java.util.TimeZone tz=java.util.TimeZone.getDefault();
        timeFmt.setTimeZone(tz);dayFmt.setTimeZone(tz);dateFmt.setTimeZone(tz);
        if(server!=null&&!page.equals("setup")&&!page.equals("loading")&&!page.equals("forget")){
            refreshData();
            if(useNativePlayer){
                if(!nativeAway&&page.equals("zLoading"))returnFromNative();
                else if(!nativeAway&&page.equals("live"))channels();
                return;
            }
            if(movie!=null&&!page.equals("failed")){boolean pause=pausedByUser;if(online!=null)startOnline();else playRecording(movie,resumeMs);pausedByUser=pause;}
            else if(video()){
                // activate() restores persisted state once; resume keeps the current selection.
                choose(channel);
            }
        }
    }
    @Override public void onStop(){
        if(fade.active())clear();
        PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
        boolean off=screenOff||(power!=null&&!power.isInteractive());
        if(Startup.resumeAfterStop(startingLive,off,prefs.contains("connection"),nativeAway,working)){
            launchPending=true;
            stopStartup();
        }
        if(page.equals("phone")){formId++;phoneError(Words.text(R.string.phone_closed));}
        active=false;ui.removeCallbacks(panelExpiry);cancelRefresh();cancelBootNetwork();flushHistory();clearNote();
        ui.removeCallbacks(toggleLong);togglePressPage=null;toggleHeld=false;
        ui.removeCallbacks(autoRead);if(guideRows!=null)guideRows.stopReading();ui.removeCallbacks(alarmTick);stopRows();
        ui.removeCallbacks(sleepExpire);
        ui.removeCallbacks(rightLong);rightPage=null;stopSmart();holdKey=0;held=false;
        ui.removeCallbacks(dialFinish);if(page.equals("digits"))clear();
        ui.removeCallbacks(longPress);stopPlayback();message="";
        super.onStop();
    }
    @Override public void onDestroy(){
        active=false;cancelRefresh();stopRows();
        if(exo!=null||vlc!=null||pendingStream)stopPlayback();
        stopSmart();actionPool.shutdownNow();
        if(removeSystemBack!=null){removeSystemBack.run();removeSystemBack=null;}
        unregisterReceiver(powerState);
        if(nativeWatch!=null){nativeWatch.close();nativeWatch=null;}
        closePhone();formId++;cancelBootNetwork();cancelGuide();ui.removeCallbacksAndMessages(null);pool.shutdownNow();logos.close();playerPool.shutdownNow();replayPool.shutdownNow();
        LibVLC retired=lib;lib=null;
        if(retired!=null){
            Runnable close=()->{try{retired.release();}catch(RuntimeException|LinkageError ignored){}};
            if(miTv)videoReleases.submit(close);else close.run();
        }
        super.onDestroy();
    }
    TextView label(String t,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(t);v.setTextSize(size*.9f);v.setTextColor(color);
        v.setTypeface(Typeface.create(bold&&size<22?"sans-serif-medium":"sans-serif",bold&&size>=22?Typeface.BOLD:Typeface.NORMAL));
        v.setPadding(dp(9),dp(4),dp(9),dp(4));v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    void panel(String name,String title,String desc,int width){
        clear();page=name;
        if("phone".equals(name)||"setup".equals(name))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(!"event".equals(name))startPanelIdle(SystemClock.uptimeMillis());
        LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);
        panelSurface(p);p.setPadding(dp(18),dp(14),dp(18),dp(14));
        boolean guideMenu=name.equals("programMenu");
        int panelWidth=Math.min(guideMenu?u(564):dp(width),getResources().getDisplayMetrics().widthPixels*86/100);
        legends=outside(p,panelWidth,-2,Gravity.CENTER,0);
        if(name.equals("saving"))legends.setVisibility(View.GONE);
        else if(name.equals("edit")){
            legends.addView(hint(Key.LEFT,Words.text(R.string.ui_previous_161)));gap(legends);
            legends.addView(hint(Key.RIGHT,Words.text(R.string.ui_next_162)));space(legends);
            legends.addView(hint(Key.OK,Words.text(R.string.ui_select_65)));
        }else if(!name.equals("event")){
            legends.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));space(legends);
            if(!name.equals("fetch")){
                String confirm=name.equals("picture")?Words.text(R.string.ui_test_output_163):name.equals("options")?Words.text(R.string.ui_select_edit_164):Words.text(R.string.ui_select_65);
                legends.addView(hint(Key.OK,confirm));
            }
        }
        if(!name.equals("edit"))appear((View)p.getParent());
        if(guideMenu){
            p.setPadding(u(17),u(15),u(17),u(12));
            TextView heading=txt(title,24,light,true);
            heading.setPadding(u(14),0,0,0);
            LinearLayout header=group(true);
            stretch(header,heading);
            TextView channelName=txt(desc,16,accent,true);
            channelName.setMaxWidth(u(235));
            header.addView(channelName);p.addView(header,-1,u(42));
        }else{
            p.addView(label(title,23,light,true));
            if(!TextUtils.isEmpty(desc))p.addView(label(desc,14,muted,false));
        }
        separator(p,8,6,3);
        scroll=new RemoteHint.Scroll(this);
        scroll.setClipToPadding(false);
        scroll.setPadding(0,guideMenu?u(4):dp(6),u(24),guideMenu?u(4):dp(5));
        p.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);
        switch(name){
            case "programMenu":case "audio":case "picture":case "sleep":case "tools":
            case "alarms":case "edit":case "firstLanguage":case "firstMethod":case "options":
                cycleRows=body;break;
        }
    }
    void focusStyle(TextView v){
        v.setFocusable(true);v.setMinHeight(dp(43));
        v.setTextColor(light);
        trackRow(v,false,v instanceof EditText?RowTone.BUTTON:RowTone.PLAIN);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(6),dp(2),dp(6),dp(2));
        body.addView(v,lp);
    }
    TextView action(String title,Runnable run){
        if(page.equals("sub")||page.equals("settings")){
            TextView action=txt(title,17,light,true);
            action.setPadding(u(14),0,u(12),0);
            action.setCompoundDrawables(null,null,new MenuIcon(Kind.NEXT,u(16),accent),null);
            action.setCompoundDrawablePadding(u(8));
            action.setFocusable(true);
            action.setOnClickListener(v->run.run());
            trackRow(action,false,RowTone.PLAIN);
            slot(body,action,45);
            return action;
        }
        TextView v=label(title,17,light,true);focusStyle(v);v.setOnClickListener(t->run.run());return v;
    }
    EditText field(String title,String initial,int type){
        cycleRows=null; // keep native input and keyboard traversal throughout forms
        body.addView(label(title,14,muted,false));
        EditText e=new EditText(this);e.setSingleLine();e.setTextSize(17);e.setInputType(type);
        e.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setSaveEnabled(false);e.setText(initial);e.setPadding(dp(12),0,dp(12),0);focusStyle(e);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return e;
    }
    String read(String key,String def){return saved==null?def:saved.optString(key,def);}
    String val(EditText e){return e.getText().toString().trim();}
    void firstLanguage(){
        formId++;
        panel("firstLanguage","JusTVH   ·   1 / 2",Words.text(R.string.ui_language_278),570);
        String[] names=Words.menuLanguages();
        names[0]+="   ·   "+GuideLogic.uiLocale(0,getApplicationContext().getResources()
                .getConfiguration().getLocales().get(0)).getDisplayLanguage(Words.locale);
        for(int i=0;i<names.length;i++){
            int index=i;
            TextView row=action(names[i],()->{save("uiLanguage",index);applyLanguage();firstMethod();});
            if(i==n("uiLanguage",0))row.requestFocus();
        }
    }
    void firstMethod(){
        panel("firstMethod","JusTVH   ·   2 / 2",Words.text(R.string.ui_connection_193),600);
        action(Words.text(R.string.phone_open),()->openPhone(this::firstMethod)).requestFocus();
        action(Words.text(R.string.phone_manual),()->setup(""));
    }
    private SetupSession phoneSession;
    private Runnable phoneBack;
    private final Runnable phoneTimeout=this::expirePhone;
    private void expirePhone(){
        if(!page.equals("phone"))return;
        if(phoneSession!=null&&phoneSession.live()){ui.postDelayed(phoneTimeout,1000);return;}
        phoneError(Words.text(R.string.phone_closed));
    }
    private void closePhone(){
        ui.removeCallbacks(phoneTimeout);
        SetupSession old=phoneSession;phoneSession=null;
        if(old!=null)old.stopAsync();
    }
    private void phoneError(String why){
        closePhone();
        body.removeAllViews();
        body.addView(label(why,16,light,false));
        action(Words.text(R.string.phone_open),()->openPhone(phoneBack)).requestFocus();
        action(Words.text(R.string.ui_back_31),phoneBack);
    }
    private java.net.InetAddress phoneAddress()throws Exception{
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        android.net.Network net=cm.getActiveNetwork();
        android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(net);
        if(cap!=null&&!cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
                &&(cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                ||cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET))){
            android.net.LinkProperties links=cm.getLinkProperties(net);
            if(links!=null)for(android.net.LinkAddress l:links.getLinkAddresses()){
                java.net.InetAddress a=l.getAddress();
                if(a instanceof java.net.Inet4Address&&a.isSiteLocalAddress())return a;
            }
        }
        throw new java.io.IOException();
    }
    private void openPhone(Runnable back){
        if(!active)return;
        phoneBack=back;
        panel("phone","JusTVH   ·   QR",Words.text(R.string.phone_open),810);
        int seq=++formId;
        action(Words.text(R.string.ui_cancel_94),back).requestFocus();
        try{
            JSONObject source=server!=null?server.cfg:saved;
            PhoneForm form=new PhoneForm(this,source==null?new JSONObject():new JSONObject(source.toString()));
            pool.execute(()->{
                try{
                    byte[] html;
                    try(java.io.InputStream in=getAssets().open("setup.html")){
                        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                        int n;byte[] buf=new byte[4096];
                        while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
                        html=bytes.toByteArray();
                    }
                    SetupSession session=new SetupSession(phoneAddress(),html,form.model.toString(),input->{
                        PhoneForm.Draft draft=form.validate(input);
                        ui.post(()->{if(phoneActive(seq))reviewPhone(seq,draft);});
                        return "review";
                    });
                    ui.post(()->{
                        if(!active||seq!=formId||!page.equals("phone")||isDestroyed()||isFinishing()){session.stopAsync();return;}
                        phoneSession=session;
                        session.start();drawPhone("");ui.postDelayed(phoneTimeout,1000);
                    });
                }catch(Exception e){
                    ui.post(()->{if(active&&seq==formId&&page.equals("phone"))phoneError(Words.text(R.string.phone_network));});
                }
            });
        }catch(Exception e){phoneError(Words.text(R.string.phone_network));}
    }
    private boolean phoneActive(int seq){
        return active&&seq==formId&&page.equals("phone")&&phoneSession!=null&&phoneSession.live()
            &&!isDestroyed()&&!isFinishing();
    }
    private void drawPhone(String notice){
        SetupSession session=phoneSession;
        body.removeAllViews();
        LinearLayout row=group(true);row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView code=new ImageView(this);code.setImageBitmap(qrBitmap(session.url));
        row.addView(code,u(250),u(250));
        LinearLayout instructions=group(false);
        instructions.addView(label(session.origin,17,light,true));
        instructions.addView(label(Words.text(R.string.phone_scan),15,light,false));
        instructions.addView(label("SHA-256",13,muted,true));
        TextView hash=label(session.fingerprint.substring(0,32)+"\n"+session.fingerprint.substring(32),14,muted,false);
        hash.setTypeface(Typeface.MONOSPACE);instructions.addView(hash);
        row.addView(instructions,new LinearLayout.LayoutParams(0,-2,1));
        body.addView(row);
        if(!notice.isEmpty())body.addView(label(notice,15,light,true));
        action(Words.text(R.string.ui_cancel_94),phoneBack).requestFocus();
    }
    private void reviewPhone(int seq,PhoneForm.Draft draft){
        body.removeAllViews();
        body.addView(label(Words.text(R.string.phone_review),17,light,true));
        body.addView(label(new Endpoint(draft.connection.optString("url"),draft.connection.optString("port")).base,16,light,true));
        for(String change:draft.changes)body.addView(label(change,14,muted,false));
        action(Words.text(R.string.ui_cancel_94),phoneBack);
        action(Words.text(R.string.ui_save_and_start_live_tv_192),()->testPhone(seq,draft));
        // Start at the first changed item, keep approval a deliberate separate key press.
        for(int i=0;i<body.getChildCount()-2;i++){
            View v=body.getChildAt(i);v.setFocusable(true);trackRow(v,false,RowTone.PLAIN);
        }
        body.getChildAt(0).requestFocus();
        scroll.scrollTo(0,0);
    }
    private void testPhone(int seq,PhoneForm.Draft draft){
        if(!phoneActive(seq)||!"review".equals(phoneSession.status))return;
        phoneSession.status="checking";
        body.removeAllViews();body.addView(label(Words.text(R.string.ui_checking_sign_in_and_channel_list_186),17,light,true));
        action(Words.text(R.string.ui_cancel_94),phoneBack).requestFocus();
        pool.execute(()->{
            try{
                Server next=new Server(draft.connection);next.discover(false);
                String profile=next.cfg.optString("profile");
                if(!profile.isEmpty()&&next.profiles.size()>1&&!next.profiles.contains(profile))
                    throw new Server.Problem(Words.text(R.string.phone_invalid)+" · "+profile);
                if(!draft.recording.isEmpty()){
                    next.configs();
                    if(!next.dvrProfiles.isEmpty()&&!next.dvrProfiles.containsKey(draft.recording))
                        throw new Server.Problem(Words.text(R.string.phone_invalid)+" · DVR");
                }
                ui.post(()->{if(phoneActive(seq))savePhone(next,draft);});
            }catch(Exception e){
                ui.post(()->{if(phoneActive(seq)){
                    phoneSession.status="ready";
                    drawPhone(error(e));
                }});
            }
        });
    }
    private void savePhone(Server next,PhoneForm.Draft draft){
        if(draft.prefs.get("bootStart")==1&&!BootReceiver.permitted(this)){
            phoneSession.status="ready";drawPhone(Words.text(R.string.boot_permission_missing));return;
        }
        working=true;
        panel("saving","JusTVH",Words.text(R.string.ui_saving_settings_194),550);
        stopPlayback();online=null;movie=null;
        pool.execute(()->{
            try{
                SharedPreferences.Editor edit=prefs.edit().putString("dvrConfig",draft.recording);
                for(Map.Entry<String,Integer> e:draft.prefs.entrySet())edit.putInt(e.getKey(),e.getValue());
                if(miPlayerSetup()){
                    int selected=draft.prefs.get("engine");
                    edit.putInt("miPlayerChoice53",selected==2?0:1).putInt("engine",selected==2?0:selected);
                }
                Vault.store(edit,next.cfg);
                BootReceiver.sync(this);
                ui.post(()->{
                    working=false;
                    if(isDestroyed()||isFinishing())return;
                    loadPlayer();numberMode=n("numberMode",0);
                    applyLanguage();colors();if(server==null)syncSmart();
                    next.nav.renameAll(Words.text(R.string.all_channels));
                    activate(next,next.cfg.optString("profile"));
                });
            }catch(Exception e){ui.post(()->{
                working=false;
                if(!isDestroyed()&&!isFinishing()){phoneBack.run();note(Words.text(R.string.ui_could_not_save_encrypted_connection__196));}
            });}
        });
    }
    void setup(String notice){
        launchPending=false;stopStartup();
        formId++;ui.removeCallbacks(refreshTick);stopPlayback();online=null;movie=null;
        panel("setup",Words.text(R.string.ui_server_sign_in_165),notice.isEmpty()?productVersion()+"   /   "+Words.text(R.string.ui_justvh_0_4_2_use_http_only_on_a_trus_166):notice,716);
        action(Words.text(R.string.phone_open),()->openPhone(()->setup("")));
        EditText url=field(Words.text(R.string.ui_server_url_host_or_ip_optional_port__167),read("url",""),17);
        EditText port=field(Words.text(R.string.ui_web_port_port_in_url_takes_precedenc_168),read("port","9981"),2);
        EditText htsp=field(Words.text(R.string.ui_htsp_port_connectivity_test_169),read("htsp","9982"),2);
        EditText user=field(Words.text(R.string.ui_username_170),read("user",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText pw=field(Words.text(R.string.ui_password_171),read("pw",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText name=field(Words.text(R.string.ui_connection_name_172),read("name",Words.text(R.string.ui_living_room_173)),1);
        EditText timeout=field(Words.text(R.string.ui_connection_timeout_in_seconds_2_to_4_174),read("timeout","8"),2);
        String oldUrl=val(url),oldPort=val(port),oldUser=val(user);
        TextWatcher guard=new TextWatcher(){
            public void afterTextChanged(Editable e){if(!oldUrl.equals(val(url))||!oldPort.equals(val(port))||!oldUser.equals(val(user)))pw.setText("");}
            public void beforeTextChanged(CharSequence t,int a,int b,int c){}
            public void onTextChanged(CharSequence t,int a,int b,int c){}
        };
        url.addTextChangedListener(guard);port.addTextChangedListener(guard);user.addTextChangedListener(guard);
        TextView err=label("",15,muted,false);
        action(Words.text(R.string.ui_test_connection_175),()->{
            try{
                JSONObject o=new JSONObject().put("url",val(url)).put("port",val(port)).put("htsp",val(htsp))
                     .put("user",val(user)).put("pw",pw.getText().toString()).put("name",val(name));
                int seconds=Integer.parseInt(val(timeout));if(seconds<2||seconds>45)throw new IllegalArgumentException();o.put("timeout",seconds);
                new Endpoint(val(url),val(port));Endpoint.port(val(htsp));
                ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(pw.getWindowToken(),0);
                connect(o,false);
            }catch(Exception e){err.setText(Words.text(R.string.ui_check_url_timeout_and_both_ports_176));ScrollView fields=scroll;if(fields!=null)fields.post(()->fields.fullScroll(View.FOCUS_DOWN));}
        });
        body.addView(err);
        if(saved!=null)action(Words.text(R.string.ui_forget_connection_on_this_device_177),()->{
            panel("forget",Words.text(R.string.ui_forget_connection_178),Words.text(R.string.ui_this_removes_only_locally_stored_set_179),590);
            action(Words.text(R.string.ui_cancel_94),()->setup("")).requestFocus();
            action(Words.text(R.string.ui_remove_local_connection_180),()->{cancelRefresh();stopSmart();clearAccountViews();resetLocal();localKey=null;profile="";prefs.edit().clear().apply();BootReceiver.sync(this);applyLanguage();saved=null;server=null;loadPlayer();useNativePlayer=wantsNative(null);numberMode=0;nav=null;colors();logos.clear();firstLanguage();});
        });
        url.requestFocus();
    }
    String error(Exception e){
        if(e instanceof Server.Problem)return e.getMessage();
        if(e instanceof javax.net.ssl.SSLException)return Words.text(R.string.ui_tls_connection_failed_check_certific_181);
        if(e instanceof java.net.UnknownHostException)return Words.text(R.string.ui_host_not_found_try_the_ip_address_182);
        if(e instanceof java.net.SocketException)return Words.text(R.string.ui_connection_interrupted_183);
        if(e instanceof java.net.SocketTimeoutException)return Words.text(R.string.ui_server_request_timed_out_184);
        return Words.text(R.string.ui_check_server_or_response_185)+e.getClass().getSimpleName()+").";
    }
    void connect(JSONObject data,boolean auto){connect(data,auto,0);}
    void connect(JSONObject data,boolean auto,int attempt){
        if(traceLive)BootReceiver.mark("TVHeadend-Verbindung");
        int seq=++formId;
        panel("loading","TVHeadend",Words.text(R.string.ui_checking_sign_in_and_channel_list_186),555);
        action(Words.text(R.string.ui_back_to_settings_187),()->{saved=data;setup("");});
        pool.execute(()->{
            try{
                Server next=new Server(data);next.discover(!auto);
                ui.post(()->{
                    if(formId!=seq||isDestroyed())return;
                    String requested=data.optString("profile",next.profiles.contains("pass")?"pass":"");
                    if(auto){if(active&&startingLive&&!isFinishing())activate(next,requested);}
                    else{saved=next.cfg;options(next,requested);}
                });
            }catch(Exception e){
                ui.post(()->{
                    if(seq!=formId||isDestroyed())return;
                    if(!auto){saved=data;setup(error(e));return;}
                    if(!active||!startingLive||isFinishing())return;
                    boolean temporary=e instanceof Server.Problem?((Server.Problem)e).retryable:
                        e instanceof java.io.IOException&&!(e instanceof javax.net.ssl.SSLException);
                    startProblem(error(e),temporary?Startup.retrySeconds(attempt):0,
                        ()->connect(data,true,attempt+1));
                });
            }
        });
    }
    String engineName(){return useNativePlayer?ZidooPlayer.NAME:engine==0?"Media3":"LibVLC";}
    private String selectedPlayer(){
        return compatibilityPlayer?Words.text(R.string.ui_automatic_271)+" · Media3":engineName();
    }
    String runningPlayer(){return exo!=null?"Media3":vlc!=null?"LibVLC":"";}
    String friendly(String p){return p.isEmpty()?Words.text(R.string.ui_server_default_138):p;}
    void options(Server next,String requested){
        panel("options",Words.text(R.string.ui_connection_streaming_188),next.stations.size()+Words.text(R.string.ui_channels_189)+next.checks,736);
        int[] selected={Math.max(0,next.profiles.indexOf(requested))};
        TextView prof=action(Words.format(R.string.profile_setting,friendly(next.profiles.get(selected[0]))),()->{});
        prof.setOnClickListener(v->{
            selected[0]=(selected[0]+1)%next.profiles.size();prof.setText(Words.format(R.string.profile_setting,friendly(next.profiles.get(selected[0]))));
        });
        TextView play=action(Words.format(R.string.player_setting,selectedPlayer()),()->{});
        if(zidooDevice){
            play.setFocusable(false);play.setClickable(false);play.setText(Words.format(R.string.player_setting,deviceChoice()));
            body.addView(label(useNativePlayer?Words.text(R.string.zidoo_help):codecs.summary(),15,muted,false));
        }
        else play.setOnClickListener(v->{pickPlayer(1-engine);play.setText(Words.format(R.string.player_setting,engineName()));});
        body.addView(label(Words.text(R.string.ui_live_tv_uses_the_web_port_191),15,muted,false));
        TextView err=label("",15,muted,false);
        action(Words.text(R.string.ui_save_and_start_live_tv_192),()->{
            if(working)return;
            String selectedProfile=next.profiles.get(selected[0]);
            try{
                JSONObject snapshot=new JSONObject(next.cfg.toString()).put("profile",selectedProfile);
                working=true;panel("saving",Words.text(R.string.ui_connection_193),Words.text(R.string.ui_saving_settings_194),550);
                pool.execute(()->{
                    try{
                        Vault.store(prefs,snapshot);
                        ui.post(()->{
                            working=false;
                            if(isDestroyed()||isFinishing())return;
                            try{next.cfg.put("profile",selectedProfile);}
                            catch(org.json.JSONException impossible){setup(Words.text(R.string.ui_could_not_apply_profile_195));return;}
                            activate(next,selectedProfile);
                        });
                    }catch(Exception e){
                        ui.post(()->{
                            working=false;
                            if(isDestroyed()||isFinishing())return;
                            note(Words.text(R.string.ui_could_not_save_encrypted_connection__196));
                            options(next,selectedProfile);
                        });
                    }
                });
            }catch(Exception e){working=false;err.setText(Words.text(R.string.ui_could_not_save_profile_197));}
        });
        body.addView(err);action(Words.text(R.string.ui_edit_credentials_198),()->{saved=next.cfg;setup("");});
        prof.requestFocus();
    }
    private void clearAccountViews(){
        cancelGuide();stopRows();gridCache.clear();closeSmartPopup();
        completedCache=upcomingCache=null;
        recordings=new ArrayList<>();scheduleList=new ArrayList<>();
        archiveReturn=scheduleReturn=previous=phoneBack=null;
        archiveStatus="";archiveReading=false;java.util.Arrays.fill(archiveSelection,"");
        clearNote();
        recordingSeen.clear();noticeServer=null;details=null;displayedEvent=null;epgWarned=false;
    }
    void activate(Server next,String p){
        stopStartup();launchPending=false;
        if(server!=null&&server!=next){
            cancelRefresh();clearAccountViews();logos.changeServer();
            syncSmart();
        }
        saved=next.cfg;server=next;profile=p;channel=0;nav=next.nav;
        String old=prefs.getString("station",""),group=prefs.getString("group","");
        channel=Startup.select(nav,next.index,old,flag("hideAll"),group);
        if(traceLive)BootReceiver.mark("Senderliste bereit");
        stopRows();gridCache.clear();loadLocal();clear();
        if(useNativePlayer&&restoreList){
            restoreList=false;
            if(restoreArchive)library(0,this::menu);else channels();
        }else if(active)tune(channel);
        else launchPending=true;
        if(!next.configsLoaded)pool.execute(next::configs);
        refreshData();
    }
    boolean video(){return page.equals("live")||page.equals("info")||page.equals("detail");}
    String bookmark(Show s){return "resume."+s.id;}
    long resume(Show s){return prefs.getLong(bookmark(s),0L);}
    boolean replayWindow(){return online!=null&&online.window;}
    long position(){
        if(replayWindow()&&loading())return resumeMs;
        return Math.max(0,exo!=null?exo.getCurrentPosition()-windowOffset:vlc!=null?vlc.getTime():resumeMs);
    }
    long duration(){
        if(replayWindow())return online.span();
        return exo!=null?exo.getDuration():vlc!=null?vlc.getLength():0;
    }
    long seekLimit(){
        if(!replayWindow())return duration();
        return exo==null?0:ReplayRules.available(online.span(),windowOffset,exo.getDuration());
    }
    void remember(){
        if(useNativePlayer||movie==null)return;
        long p=position(),length=duration();
        resumeMs=GuideLogic.bookmark(p,length,ended,resumeMs);
        if(online==null&&resume(movie)!=resumeMs)prefs.edit().putLong(bookmark(movie),resumeMs).apply();
    }
    Future<?> ticketTask;
    Runnable startTimeout;
    long stableSince;
    private Zap zap;
    private long inputAt,lastStep=-1;
    private boolean directionHeld,reusedPlayer,directPlayer;
    private Player.Listener liveListener;
    private PlayerView exoView;
    private View videoCover;
    private void uncover(){
        if(videoCover!=null){screen.removeView(videoCover);videoCover=null;}
    }
    private int playerMode;
    private boolean playerSubs;
    private int playerOutput;
    // Build 40's per-station values are intentionally ignored. Use the actual
    // player mode, not a pending change to the next stream's output preference.
    private String syncInput=AudioSync.UNKNOWN;
    private Integer syncPreview;
    private TextView syncValue,syncReport;
    private String lastSyncLog="";
    private int baseDelay(){return syncPreview==null?n("audioDelay",0):syncPreview;}
    private int trimDelay(){
        if(!zidooDevice||playerOutput!=2)return 0;
        return AudioSync.trim(playerOutput,syncInput,n("ddStereo",0),n("ddSurround",0));
    }
    private int wantedDelay(){return AudioSync.total(baseDelay(),trimDelay());}
    private boolean applyDelay(){
        if(vlc==null)return false;
        long us=AudioSync.micros(wantedDelay());
        try{return vlc.getAudioDelay()==us||vlc.setAudioDelay(us);}
        catch(RuntimeException ignored){return false;}
    }
    private final Runnable verifyDelay=new Runnable(){
        @Override public void run(){
            if(!active||!zidooDevice||vlc==null||useNativePlayer)return;
            try{
                String next=LiveAudio.input(vlc);
                boolean changed=!next.equals(syncInput);
                syncInput=next;
                if(changed||vlc.getAudioDelay()!=AudioSync.micros(wantedDelay()))applyDelay();
                long readback=vlc.getAudioDelay()/1000L;
                Media.VideoTrack track=vlc.getCurrentVideoTrack();
                String resolution=track!=null&&track.height>0?track.width+"x"+track.height:"unknown";
                String line="Z9X AV mode="+(playerOutput==2?"passthrough":playerOutput==1?"pcm":"auto")+
                    " video="+resolution+" requestedMs="+wantedDelay()+" vlcMs="+readback+
                    " input="+syncInput+" baseMs="+baseDelay()+" trimMs="+trimDelay();
                if((BuildConfig.DEBUG||n("stats",0)==1)&&!line.equals(lastSyncLog)){android.util.Log.i("JusTVH",line);lastSyncLog=line;}
                if(syncValue!=null)displaySync();
            }catch(RuntimeException ignored){}
            if(playerOutput==2)ui.postDelayed(this,2000);
        }
    };
    private void checkDelaySoon(){
        if(!zidooDevice||vlc==null)return;
        ui.removeCallbacks(verifyDelay);
        ui.postDelayed(verifyDelay,650);
    }
    private boolean syncAvailable(){
        return zidooDevice&&vlc!=null&&active&&!loading()&&stableSince!=0&&!useNativePlayer&&movie==null;
    }
    private void displaySync(){
        int value=baseDelay();
        syncValue.setText(value==0?"0 ms":Math.abs(value)+" ms"+Words.text(value<0?R.string.ui_earlier_264:R.string.ui_later_263));
        String readback="—";
        try{if(vlc!=null)readback=(vlc.getAudioDelay()/1000L)+" ms";}catch(RuntimeException ignored){}
        String signal=syncInput.equals("ac3-2")?"DD 2.0":syncInput.equals("ac3-6")?"DD 5.1":syncInput;
        syncReport.setText(Words.format(R.string.sync_status,signal,Words.text(R.string.z9x_trim),trimDelay(),readback));
    }
    private void openSync(){
        if(!syncAvailable()){backToVideo();return;}
        clear();
        page="audioSync";
        syncPreview=n("audioDelay",0);
        LinearLayout panel=group(true);
        panelSurface(panel);
        panel.setPadding(u(16),u(8),u(16),u(8));
        LinearLayout footer=outside(panel,u(1020),u(66),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0);
        LinearLayout titles=group(false);
        titles.addView(txt(Words.text(R.string.z9x_delay)+"   ·   "+(playerOutput==2?Words.text(R.string.label_passthrough):playerOutput==1?"PCM":Words.text(R.string.ui_automatic_271)),19,light,true));
        syncReport=txt("",16,muted,false);titles.addView(syncReport);
        stretch(panel,titles);
        syncValue=txt("",24,light,true);
        syncValue.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(syncValue);
        displaySync();
        footer.addView(hint(Key.LEFT,"25 ms"+Words.text(R.string.ui_earlier_264)));space(footer);
        footer.addView(hint(Key.RIGHT,"25 ms"+Words.text(R.string.ui_later_263)));space(footer);
        footer.addView(hint(Key.UP,"±500 ms"));space(footer);
        footer.addView(hint(Key.DOWN,"0 ms"));space(footer);
        footer.addView(hint(Key.OK,Words.text(R.string.save_rule)));space(footer);
        footer.addView(hint(Key.BACK,Words.text(R.string.ui_cancel_94)));
    }
    private void previewSync(int direction){
        if(!syncAvailable()){clear();return;}
        int old=syncPreview;
        syncPreview=direction==2?AudioSync.compare(old):direction==0?0:AudioSync.step(old,direction);
        if(!applyDelay()){
            syncPreview=old;
            note(Words.text(R.string.ui_change_not_confirmed_109));
        }
        displaySync();checkDelaySoon();
    }
    private void saveSync(){
        if(!syncAvailable()||syncPreview==null){clear();return;}
        if(!applyDelay()){note(Words.text(R.string.ui_change_not_confirmed_109));return;}
        save("audioDelay",syncPreview);
        clear();
        note(Words.text(R.string.ui_changes_saved_374));
    }
    private void endSync(){
        syncPreview=null;syncValue=syncReport=null;
        if(vlc!=null){applyDelay();checkDelaySoon();}
    }


    // Invalidate all callbacks before opening another ticket. The main thread
    // owns the surface and active players. Only detached players may retire off-thread.
    void invalidatePlayback(){
        if(page.equals("audioSync"))clear();
        ui.removeCallbacks(verifyDelay);
        syncInput=AudioSync.UNKNOWN;lastSyncLog="";
        cancelLeft();
        if(page.equals("audio"))clear();
        uncover();
        vlcLive=null;ui.removeCallbacks(vlcCheck);
        epoch++;ui.removeCallbacks(settleSound);reportedTracks=reportedSupported=-1;ui.removeCallbacks(refreshSound);showAudioChoice(false);resetOffer();remember();pendingStream=false;windowOffset=0;
        ui.removeCallbacks(checkpoint);ui.removeCallbacks(transportTick);
        if(ticketJob!=null){ticketJob.cancel();ticketJob=null;}
        if(ticketTask!=null){ticketTask.cancel(true);ticketTask=null;playerPool.purge();}
        if(startTimeout!=null){ui.removeCallbacks(startTimeout);startTimeout=null;}
        if(deferredTune!=null){ui.removeCallbacks(deferredTune);deferredTune=null;}
        if(deferredOpen!=null){ui.removeCallbacks(deferredOpen);deferredOpen=null;}
        if(retryStream!=null){ui.removeCallbacks(retryStream);retryStream=null;}
        openAfter=0;directionHeld=false;pendingSeek=-1;stableSince=0;
    }
    void stopPlayback(){
        invalidatePlayback();releasePlayers();lastStep=-1;
    }
    private void releasePlayers(){releasePlayers(false);}
    private void releasePlayers(boolean keepView){
        // The view owns the TV surface. Its lifetime can span several live
        // players, while codec, listener and stream remain owned by one tune.
        keepView=keepView&&exoView!=null&&exoView.getParent()==screen;
        reusedPlayer=false;directPlayer=false;
        ExoPlayer oldExo=exo;exo=null;
        if(oldExo!=null){
            try{if(liveListener!=null)oldExo.removeListener(liveListener);}catch(RuntimeException ignored){}
            final boolean[] timeout={false};
            if(miTv)try{
                oldExo.addListener(new Player.Listener(){
                    @Override public void onPlayerError(PlaybackException error){
                        if(error.errorCode==PlaybackException.ERROR_CODE_TIMEOUT)timeout[0]=true;
                    }
                });
            }catch(RuntimeException ignored){keepView=false;}
            long begin=SystemClock.elapsedRealtime();
            try{if(exoView!=null)exoView.setPlayer(null);}catch(RuntimeException ignored){keepView=false;timeout[0]=true;}
            long detached=SystemClock.elapsedRealtime();
            try{oldExo.release();}catch(RuntimeException ignored){keepView=false;timeout[0]=true;}
            long done=SystemClock.elapsedRealtime();
            if(miTv){
                liveMark("exo_detach_"+(detached-begin)+"_release_"+(done-detached));
                if(timeout[0]||done-detached>=500||detached-begin>=2000){
                    liveMark("exo_cooldown");keepView=false;exoCooldown=done+450;
                }
            }
        }
        liveListener=null;if(!keepView)exoView=null;
        MediaPlayer oldVlc=vlc;vlc=null;
        retireVlc(oldVlc);
        if(!keepView&&screen.getChildCount()!=0)screen.removeAllViews();
    }
    private boolean canReuse(int target){
        if(miTv&&engine==1)return false;
        boolean compatible=engine==0?exo!=null&&liveListener!=null&&exoView!=null:
            vlc!=null&&playerMode==videoMode()+16*n("deint",0)
                &&playerSubs==flag("subtitles")&&playerOutput==n("output",0);
        return Zap.reusable(flag("reuseLive"),movie==null&&online==null,stableSince!=0&&!loading(),
            channel!=target,compatible,directPlayer);
    }
    private void retire(boolean keep){
        if(keep){
            try{
                if(exo!=null){
                    exo.removeListener(liveListener);liveListener=null;
                    exo.stop();exo.clearMediaItems();
                }else{
                    vlc.setEventListener(null);vlc.stop();
                }
                reusedPlayer=true;
                return;
            }catch(RuntimeException badReset){zap.fallback=true;}
        }
        releasePlayers(miTv&&engine==0&&!zap.fallback&&vlc==null);
    }
    final Runnable checkpoint=this::savePosition;
    void savePosition(){
        if(movie==null||!active)return;
        if(replayWindow()&&position()>=duration()){finishStream(epoch);return;}
        remember();armCheckpoint();
    }
    void armCheckpoint(){
        ui.removeCallbacks(checkpoint);
        long delay=15000;
        if(replayWindow()&&!pausedByUser)delay=Math.max(250,Math.min(delay,duration()-position()));
        ui.postDelayed(checkpoint,delay);
    }
    void choose(int id){
        nav.follow(id);
        tune(id);
    }

    String togglePressPage;
    boolean toggleHeld;
    final Runnable toggleLong=this::handleToggleLong;
    int playKey(){return ZidooRules.playKey(zidooDevice,n("simpleRemote",0));}
    private boolean audioLeftContext(){
        return toggleContext()||(zidooDevice&&active&&server!=null&&movie==null&&page.equals("detail")&&multiAudio);
    }
    boolean toggleContext(){return active&&server!=null&&movie==null&&(page.equals("live")||page.equals("info"));}
    void toggleChannel(){if(toggleContext())recall(GuideLogic.previous(recent,server.stations.get(channel).id));}
    void handleToggleLong(){if(togglePressPage!=null&&toggleContext()&&page.equals(togglePressPage)){toggleHeld=true;toggleChannel();}}

    final Runnable sleepExpire=this::expireSleep;
    void expireSleep(){stopPlayback();finish();}
    void setSleep(long seconds){
        ui.removeCallbacks(sleepExpire);
        if(seconds>0)ui.postDelayed(sleepExpire,seconds*1000L);
        note(seconds>0?Words.text(R.string.ui_sleep_timer_enabled_199):Words.text(R.string.ui_sleep_timer_disabled_200));backToVideo();
    }
    void sleepMenu(){
        Show e=current(channel);
        panel("sleep",Words.text(R.string.ui_sleep_timer_201),Words.text(R.string.ui_stop_playback_automatically_202),600);
        action(e==null?Words.text(R.string.ui_30_minutes_203):Words.text(R.string.ui_at_programme_end_204)+tm(e.stop),()->setSleep(e==null?1800:Math.max(1,e.stop-Show.now()))).requestFocus();
        for(int minutes:new int[]{15,30,60,90,120})action(minutes+Words.text(R.string.ui_minutes_205),()->setSleep(minutes*60L));
        action(Words.text(R.string.ui_disabled_206),()->setSleep(0));
    }
    Runnable deferredTune, deferredOpen, retryStream;
    private long openAfter;
    private boolean mayOpen(int seq){
        return Zap.current(seq,epoch,active,isFinishing()||isDestroyed(),pendingStream);
    }
    // A ticket can complete before the remote settles. Never hold a live player
    // for an intermediate station. Only the UI thread consumes the latest ticket.
    private void acceptTicket(int seq,NetJob job,Server src,int index,String before,
                              String link,boolean direct,Zap trace){
        if(job!=ticketJob||src!=server||!mayOpen(seq))return;
        ticketJob=null;ticketTask=null;
        Runnable open=()->{
            if(!mayOpen(seq)||src!=server||index!=channel)return;
            deferredOpen=null;
            startPlayer(seq,Uri.parse(link),direct);
            if(epoch==seq&&movie==null&&page.equals("info")&&liveBar!=null
                    &&!java.util.Objects.equals(before,src.stations.get(index).playlistLogo))
                liveBar.bindLogo(displayedEvent);
        };
        long wait=Zap.remaining(openAfter,SystemClock.elapsedRealtime());
        if(wait==0)open.run();
        else{deferredOpen=open;ui.postDelayed(open,wait);}
    }
    void tune(int id){switchLive(id,0,false,0);lastStep=-1;}
    void tune(int id,boolean heldDirection){
        long now=inputAt!=0?inputAt:SystemClock.elapsedRealtime();
        int delay=Zap.ticketDelay(miTv,heldDirection,lastStep,now);
        int gate=miTv&&engine==1?Zap.vlcGate(heldDirection,lastStep,now,loading()):
            Zap.gate(miTv,heldDirection,lastStep,now,loading());
        lastStep=now;
        switchLive(id,delay,heldDirection,gate);
    }
    private void switchLive(int id,int delay,boolean heldDirection,int gate){
        if(!active||isFinishing()||isDestroyed()||server==null||id<0||id>=server.stations.size())return;
        if(!gridJobs.isEmpty())stopRows();
        if(!gridCache.isEmpty())gridCache.clear();
        long now=SystemClock.elapsedRealtime();
        boolean keep=delay==0&&canReuse(id);
        if(miTv){
            Runtime heap=Runtime.getRuntime();
            liveMark("step_"+gate+"_heap_"+((heap.totalMemory()-heap.freeMemory())>>20)+"_of_"+(heap.maxMemory()>>20));
        }
        invalidatePlayback();
        openAfter=now+gate;
        zap=new Zap(inputAt,now);
        online=null;movie=null;channel=id;retries=0;ticketDenied=false;resumeMs=0;ended=false;
        useNativePlayer=wantsNative(null);
        if(useNativePlayer){
            releasePlayers();nativeLoading();requestStream(false);return;
        }
        if(delay==0){
            // Queue network I/O before the old player is retired. Even an
            // immediate response is posted back to this same UI event loop.
            requestStream(false);
        }else{
            pendingStream=true;message=Words.text(R.string.ui_loading_channel_207);
            int stamp=epoch;
            Server source=server;
            directionHeld=heldDirection;
            deferredTune=()->{
                if(!mayOpen(stamp)||source!=server||channel!=id)return;
                deferredTune=null;directionHeld=false;
                requestStream(false);
            };
            ui.postDelayed(deferredTune,delay);
        }
        long reset=SystemClock.elapsedRealtime();
        if(miTv)liveMark("retire_begin");
        retire(keep);
        zap.teardown=SystemClock.elapsedRealtime()-reset;
        if(miTv)liveMark("retire_"+zap.teardown+"_ms");
        info();
    }
    void playRecording(Show s,long pos){
        stopPlayback();online=null;movie=s;resumeMs=pos;ended=false;retries=0;ticketDenied=false;pausedByUser=false;
        useNativePlayer=wantsNative(null);
        if(useNativePlayer)nativeLoading();
        requestStream(!useNativePlayer);
    }
    void requestStream(boolean display){
        start=SystemClock.elapsedRealtime();
        int seq=epoch,index=channel;Server src=server;String preset=profile;Show film=movie;
        boolean fresh=retries>0;
        boolean direct=Playback.direct(ticketDenied,retries,zidooDevice,src.anon);
        pendingStream=true;message=direct?Words.text(R.string.ui_loading_stream_via_media3_208):fresh?Words.text(R.string.ui_loading_new_streaming_ticket_209):Words.text(R.string.ui_loading_14)+(film==null?Words.text(R.string.ui_channel_210):Words.text(R.string.ui_recording_211));
        Zap trace=film==null?zap:null;
        if(trace!=null)trace.queued=start;
        NetJob job=new NetJob();ticketJob=job;
        ticketTask=playerPool.submit(()->{
            if(seq!=epoch)return;
            try{
                job.check();
                if(trace!=null)trace.ticketStart=SystemClock.elapsedRealtime();
                String before=src.stations.get(index).playlistLogo;
                String link=direct?src.ep.direct(film==null?src.stations.get(index).id:film.id,preset,film!=null):
                    film==null?src.stream(index,preset,fresh,job):src.file(film,fresh,job);
                if(trace!=null)trace.ticketEnd=SystemClock.elapsedRealtime();
                job.check();
                if(seq==epoch)ui.post(()->acceptTicket(seq,job,src,index,before,link,direct,trace));
            }catch(Exception e){
                if(seq==epoch)ui.post(()->{
                    if(ticketJob==job&&mayOpen(seq))failure(seq,error(e),Server.failureKind(e));
                });
            }
        });
        startTimeout=()->{if(epoch==seq&&loading())failure(seq,Words.text(R.string.ui_no_picture_after_25_seconds_212),
                movie==null&&(!miTv||videoReleases.remaining(SystemClock.elapsedRealtime())==0)?Playback.Fault.NO_PICTURE:Playback.Fault.FINAL);};
        ui.postDelayed(startTimeout,25000);
        if(display){if(film==null)info();else transport();}
    }
    void ready(int seq,String label){
        if(seq!=epoch||!active||!loading())return;
        if(startTimeout!=null){ui.removeCallbacks(startTimeout);startTimeout=null;}
        stableSince=SystemClock.elapsedRealtime();
        long elapsed=movie==null&&zap!=null?zap.total(stableSince):stableSince-start;
        reusedPlayer=false;
        pendingStream=false;message=label+Words.text(R.string.ui_after_213)+elapsed+" ms   ·   "+(exo!=null?"Media3":"LibVLC")+"   ·   "+friendly(profile);
        liveMark(exo!=null?"media3_frame":"vlc_vout");
        if(miTv&&online!=null)BootReceiver.mark(BUILD_MARK+"playback_ready");
        if(!zidooDevice&&online==null&&!compatibilityPlayer){
            if(miTv&&userPickedPlayer&&!directPlayer){
                prefs.edit().putInt("engine",engine).putInt("miPlayerChoice53",1).apply();
                userPickedPlayer=false;
            }else if(!miTv&&n("engine",1)!=engine)save("engine",engine);
        }
        // Never block the first-frame UI update on a native track query.
        ui.removeCallbacks(refreshSound);
        ui.removeCallbacks(settleSound);
        soundPass=0;
        ui.postDelayed(settleSound,exo!=null?0:250);
        if(movie==null&&zap!=null){
            liveMark("zap_"+elapsed+"_ms");
            if(miTv)liveMark(zap.timing(stableSince));
        }
        if(movie!=null){
            if(resumeMs>0&&(online==null||!online.window))seek(resumeMs);
            if(pausedByUser){if(exo!=null)exo.pause();else if(vlc!=null)vlc.pause();}
            armCheckpoint();if(inTransport()){updatePosition();armTransport();}
            return;
        }
        ui.removeCallbacks(replayCheck);
        if(n("restart",0)>0)ui.postDelayed(replayCheck,Zap.BACKGROUND_MS);
        String stationId=server.stations.get(channel).id,groupId=nav.groups.get(nav.active).key;
        seen(stationId,groupId);
        if(!stationId.equals(prefs.getString("station",""))||!groupId.equals(prefs.getString("group","")))
            prefs.edit().putString("station",stationId).putString("group",groupId).apply();
        if(traceLive){traceLive=false;BootReceiver.mark("Live-Videoausgabe aktiv");}
        acknowledgeLiveStart();
        if(!fade.active()&&(page.equals("info")||page.equals("detail"))){
            if(page.equals("info")&&liveBar!=null&&liveBar.needsUpdate())liveBar.bind();
            else if(page.equals("detail")&&displayedEvent==null)renderDetail();
            else{if(state!=null)state.setText(message);armInfo();}
        }
    }
    void failure(int seq,String why){failure(seq,why,Playback.Fault.FINAL);}
    private void failure(int seq,String why,Playback.Fault fault){
        if(seq!=epoch||!active||isFinishing()||isDestroyed())return;
        liveMark(fault==Playback.Fault.NO_PICTURE?"no_frame":
                ticketJob!=null?"ticket_failure":"player_failure");
        if(useNativePlayer){nativeError(why);return;}
        if(zidooDevice&&deviceMode()==0&&nativeInstalled&&loading()&&vlc!=null&&!reusedPlayer&&
            (video()||inTransport())&&fault==Playback.Fault.NO_PICTURE){
            handOff();return;
        }
        if(online!=null){
            note(Words.text(R.string.ui_online_stream_unavailable_returning__214));
            tune(channel);return;
        }
        // One cold recovery only for a failed warm player, never for a failed ticket.
        if(fault!=Playback.Fault.FINAL&&reusedPlayer&&movie==null&&loading()&&zap!=null&&zap.reused&&!zap.fallback){
            zap.fallback=true;
            stopPlayback();
            requestStream(video());return;
        }
        if(stableSince!=0&&movie==null){
            // A later reconnect must not include the entire viewing session.
            zap=new Zap(0,SystemClock.elapsedRealtime());
        }
        boolean foreground=video()||inTransport()||page.equals("audio");
        if(stableSince!=0&&SystemClock.elapsedRealtime()-stableSince>60000){retries=0;ticketDenied=false;}
        ticketDenied=fault==Playback.Fault.TICKET_AUTH;
        stopPlayback();
        int delay=Playback.retryMs(fault,retries);
        if(delay>=0){
            int stamp=epoch;
            retries++;
            pendingStream=true;message=Words.text(R.string.ui_retrying_stream_215);
            Server source=server;
            retryStream=()->{
                if(!mayOpen(stamp)||source!=server)return;
                retryStream=null;requestStream(video()||inTransport());
            };
            ui.postDelayed(retryStream,delay);
            return;
        }
        message=why;
        if(!foreground){note(why);return;}
        panel("failed",Words.text(R.string.ui_playback_failed_218),why+(retries>0?"   ·   "+retries+Words.text(R.string.ui_retries_219):""),740);
        action(Words.text(R.string.ui_try_again_220),this::restartPlayer).requestFocus();
        if(zidooDevice){
            if(nativeInstalled)action(Words.text(R.string.ui_test_with_222)+ZidooPlayer.NAME+Words.text(R.string.ui__223),this::handOff);
        }else{
            if(movie==null)action(Words.text(R.string.ui_change_video_output_221),this::picture);
            action(Words.text(R.string.ui_test_with_222)+(engine==0?"LibVLC":"Media3")+Words.text(R.string.ui__223),this::swap);
        }
        if(movie==null)action(Words.text(R.string.ui_channel_list_224),this::channels);else action(Words.text(R.string.ui_recordings_225),this::leaveMovie);
        action(Words.text(R.string.ui_server_sign_in_165),()->setup(""));
    }
    void finishStream(int seq){
        if(seq!=epoch)return;
        if(movie==null){failure(seq,Words.text(R.string.ui_stream_ended_226),Playback.Fault.NETWORK);return;}
        if(loading()){failure(seq,Words.text(R.string.ui_stream_ended_226));return;}
        ended=true;leaveMovie();
    }
    void startPlayer(int seq,Uri uri,boolean direct){
        if(!mayOpen(seq))return;
        if(useNativePlayer){nativeLaunch(seq,uri.toString());return;}
        if(miTv){
            long now=SystemClock.elapsedRealtime();
            long wait=Math.max(videoReleases.remaining(now),Zap.remaining(exoCooldown,now));
            if(wait>0){
                deferredOpen=()->{
                    if(!mayOpen(seq))return;
                    deferredOpen=null;startPlayer(seq,uri,direct);
                };
                ui.postDelayed(deferredOpen,wait);return;
            }
        }
        if(movie==null&&zap!=null)zap.playerStart=SystemClock.elapsedRealtime();
        try{
            liveMark((engine==0||direct)?"media3_open":"vlc_open");
            directPlayer=direct;
            if(reusedPlayer&&zap!=null){
                zap.reused=true;
                // Bound an unsuccessful warm start without shortening the normal
                // timeout on cold starts or on a slow ticket request.
                ui.removeCallbacks(startTimeout);
                startTimeout=()->{if(seq==epoch&&loading())failure(seq,Words.text(R.string.ui_stream_ended_226),Playback.Fault.PLAYER);};
                ui.postDelayed(startTimeout,6000);
            }
            // Sliding HLS replay windows need Media3 timeline timestamps.
            if(engine==0||direct||(online!=null&&(!zidooDevice||online.window))){
                if(exo==null){
                    if(direct&&engine!=0)note(Words.text(R.string.ui_ticket_rejected_trying_media3_for_th_227));
                    PlayerView view=exoView;
                    if(view==null){
                        view=new PlayerView(this);view.setUseController(false);view.setFocusable(false);
                        view.setKeepContentOnPlayerReset(false);
                        view.setShutterBackgroundColor(Color.BLACK);
                        screen.addView(view);
                    }
                    ExoPlayer.Builder builder=miTv
                            ?new ExoPlayer.Builder(this,new androidx.media3.exoplayer.DefaultRenderersFactory(this)
                                .setEnableDecoderFallback(true))
                            :new ExoPlayer.Builder(this);
                    if(movie==null&&online==null&&miTv){
                        builder.setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder()
                                .setBufferDurationsMs(4000,10000,Zap.START_MS,Zap.REBUFFER_MS)
                                .setTargetBufferBytes(Zap.LIVE_TARGET_BYTES)
                                .setPrioritizeTimeOverSizeThresholds(false).build());
                    }
                    if(direct||online!=null){
                        androidx.media3.datasource.okhttp.OkHttpDataSource.Factory ds=
                            new androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(online!=null?Replay.playback:server.isolated(true));
                        builder.setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(ds));
                    }
                    exo=builder.build();exoView=view;view.setPlayer(exo);
                }
                exo.setTrackSelectionParameters(exo.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setPreferredAudioLanguage(language("audioLang")).setPreferredTextLanguage(language("subLang")).setTrackTypeDisabled(C.TRACK_TYPE_TEXT,!flag("subtitles")).build());
                final boolean guardFrame=miTv&&movie==null&&online==null;
                if(guardFrame){
                    uncover();
                    videoCover=new View(this);
                    videoCover.setBackgroundColor(Color.BLACK);
                    screen.addView(videoCover,-1,-1);
                }
                liveListener=new Player.Listener(){
                    boolean positioned,frame;
                    private void present(){
                        if(seq!=epoch||!active||exo==null||!loading()||liveListener!=this)return;
                        if(!Zap.reveal(guardFrame,frame,exo.isPlaying()))return;
                        uncover();
                        MainActivity.this.ready(seq,Words.text(R.string.ui_first_frame_229));
                    }
                    @Override public void onIsPlayingChanged(boolean value){
                        if(value&&guardFrame)present();
                    }
                    @Override public void onTracksChanged(androidx.media3.common.Tracks tracks){audioEvent(seq);}
                    @Override public void onTimelineChanged(Timeline timeline,int reason){
                        if(seq!=epoch||online==null||!online.window||timeline.isEmpty()||exo==null)return;
                        Timeline.Window w=timeline.getWindow(0,new Timeline.Window());
                        if(w.windowStartTimeMs==C.TIME_UNSET||w.getDurationMs()<=0)return;
                        windowOffset=online.show.start*1000-w.windowStartTimeMs;
                        if(!positioned){
                            if(!w.isSeekable||!ReplayRules.canResume(resumeMs,windowOffset,online.span(),w.getDurationMs())){
                                ui.post(()->failure(seq,Words.text(R.string.ui_time_window_expired_228)));return;
                            }
                            positioned=true;
                            exo.seekTo(windowOffset+resumeMs);
                            if(!pausedByUser)exo.play();
                        }
                    }
                    @Override public void onRenderedFirstFrame(){
                        if(seq!=epoch||!active||exo==null)return;
                        if(online!=null&&online.window&&!positioned)return;
                        frame=true;present();
                    }
                    @Override public void onPlayerError(PlaybackException e){
                        if(seq!=epoch||liveListener!=this||!active)return;
                        if(seq==epoch)liveMark("media3_error_"+e.errorCode);
                        if(seq==epoch&&miTv&&online!=null)BootReceiver.mark(BUILD_MARK+"playback_error_"+e.errorCode);
                        String problem="Media3 · "+e.getErrorCodeName();
                        Playback.Fault kind;
                        switch(e.errorCode){
                            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:
                            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:
                                kind=Playback.Fault.NETWORK;break;
                            case PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND:
                            case PlaybackException.ERROR_CODE_IO_NO_PERMISSION:
                            case PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED:
                            case PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES:
                            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
                                kind=Playback.Fault.FINAL;break;
                            default:kind=Playback.Fault.PLAYER;
                        }
                        for(Throwable t=e;t!=null;t=t.getCause())if(t instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException){
                            int status=((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)t).responseCode;
                            kind=Playback.http(status,false);
                            problem="HTTP "+status+Words.text(R.string.ui_check_stream_access_230);break;
                        }
                        String reason=problem;Playback.Fault fault=kind;ui.post(()->failure(seq,reason,fault));
                    }
                    @Override public void onPlaybackStateChanged(int st){
                        if(st==Player.STATE_ENDED&&liveListener==this&&epoch==seq)
                            ui.post(()->finishStream(seq));
                    }
                };
                exo.addListener(liveListener);
                exo.setMediaItem(MediaItem.fromUri(uri));exo.prepare();
                if(online==null||!online.window)exo.play();
            }else{
                vlcId=seq;
                vlcLive=miTv&&movie==null?new VlcLive():null;
                int mode=videoMode(),filter=n("deint",0),key=mode+16*filter;
                if(lib!=null&&libMode!=key){lib.release();lib=null;}
                if(lib==null){lib=new LibVLC(this,Picture.options(mode,filter));libMode=key;}
                if(vlc==null){
                    VLCVideoLayout view=new VLCVideoLayout(this);screen.addView(view);
                    vlc=new MediaPlayer(lib);vlc.attachViews(view,null,flag("subtitles"),false);
                }
                playerMode=key;playerSubs=flag("subtitles");
                int out=n("output",0);playerOutput=out;
                if(out!=0)vlc.setAudioOutputDevice(out==1?"pcm":"encoded");
                final MediaPlayer owner=vlc;
                vlc.setEventListener(event->{
                    if(seq!=epoch)return;
                    int type=event.type;
                    if(type==MediaPlayer.Event.ESAdded||type==MediaPlayer.Event.ESDeleted||type==MediaPlayer.Event.ESSelected)
                        ui.post(()->{
                            if(seq!=epoch||!active||vlc!=owner)return;
                            if(zidooDevice&&type==MediaPlayer.Event.ESSelected&&!loading()){
                                syncInput=LiveAudio.input(vlc);applyDelay();checkDelaySoon();
                            }
                            audioEvent(seq);
                        });
                    if(type==MediaPlayer.Event.Playing||type==MediaPlayer.Event.Vout||type==MediaPlayer.Event.Stopped){
                        final boolean output=type==MediaPlayer.Event.Vout&&event.getVoutCount()>0;
                        ui.post(()->{
                            if(seq!=epoch||!active||vlc!=owner)return;
                            long now=SystemClock.elapsedRealtime();
                            if(type==MediaPlayer.Event.Playing){
                                liveMark("vlc_playing");applyDelay();
                                if(zidooDevice)checkDelaySoon();
                                if(vlcLive!=null)vlcLive.playing(now);
                            }else if(type==MediaPlayer.Event.Vout){
                                if(vlcLive==null){if(output)videoOutput(seq);return;}
                                liveMark(output?"vlc_output_on":"vlc_output_off");
                                vlcLive.output(output,now);
                            }else if(vlcLive!=null){
                                liveMark("vlc_stopped");vlcLive.stopped(now);
                            }
                            if(vlcLive!=null)scheduleVlcCheck();
                        });
                    }
                    if(type==MediaPlayer.Event.EncounteredError)ui.post(()->failure(seq,Words.text(R.string.ui_libvlc_stream_unavailable_check_chan_232),Playback.Fault.PLAYER));
                    if(type==MediaPlayer.Event.EndReached)ui.post(()->finishStream(seq));
                });
                Media media=new Media(lib,uri);
                try{
                    media.addOption(":network-caching="+n("buffer",movie==null?Zap.BUFFER_MS:900));
                    media.setHWDecoderEnabled(Picture.hardware(mode),zidooDevice);
                    if(zidooDevice){
                        android.util.Log.i("JusTVH","Z9X LibVLC MediaCodec requested");
                        media.addOption(":mediacodec-dr");
                        // LibVLC 3 takes an initial absolute delay in milliseconds.
                        // Runtime setAudioDelay uses the same absolute target in microseconds.
                        media.addOption(":audio-desync="+baseDelay());
                    }
                    media.addOption(":ts-es-id-pid");
                    if(!Picture.direct(mode)){media.addOption(":no-mediacodec-dr");media.addOption(":no-omxil-dr");}
                    media.addOption(":audio-language="+GuideLogic.vlc(language("audioLang")));
                    if(!flag("subtitles"))media.addOption(":no-spu");else media.addOption(":sub-language="+GuideLogic.vlc(language("subLang")));
                    vlc.setMedia(media);
                }finally{media.release();}
                vlc.play();
            }
        }catch(RuntimeException|LinkageError e){failure(seq,engineName()+" · "+e.getClass().getSimpleName(),e instanceof LinkageError?Playback.Fault.FINAL:Playback.Fault.PLAYER);}
    }
    String clock(long ms){long s=Math.max(0,ms/1000);return String.format(Words.locale,"%d:%02d:%02d",s/3600,s/60%60,s%60);}
    // The info bar has the same OK cycle for TV and recordings.
    int control=-1;
    boolean pausedByUser;
    TextView positionText,remainingText,loadingText;
    android.graphics.drawable.ClipDrawable played;
    TextView[] buttons;
    final Runnable transportTick=new Runnable(){
        public void run(){
            if(!active||movie==null||!inTransport())return;
            updatePosition();ui.postDelayed(this,500);
        }
    };
    boolean inTransport(){return page.equals("transport")||page.equals("movieDetail");}
    boolean pendingStream;
    boolean loading(){return pendingStream;}
    void transport(){renderTransport(false,-1);}
    void renderTransport(boolean more,int selected){
        if(movie==null)return;
        boolean opening=!inTransport();
        clear();page=more?"movieDetail":"transport";updateAudioChoice();
        control=selected==5&&!multiAudio?4:selected;
        LinearLayout l=infobar(more,false);
        LinearLayout top=group(true);
        Integer id=server.index.get(movie.channel);
        if(id!=null)top.addView(logo(id,movie),u(76),u(51));
        LinearLayout titles=group(false);titles.setPadding(u(10),0,u(8),0);
        String source=online==null?recorded(movie):online.source()+(online.window?Words.text(R.string.ui_time_shifted_233):"");
        titles.addView(txt(source+"    ·    "+(id==null?movie.name:stationLabel(id)),16,muted,true));
        titles.addView(txt(movie.title,26,light,true));stretch(top,titles);
        l.addView(top,-1,u(59));
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        Overlay layout=new Overlay(dm.widthPixels,dm.heightPixels,more,false);
        addClock(layout);playbackHints=lowerRow(layout);
        if(more){reading=reader(movie.description);l.addView(reading,-1,u(Playback.DETAIL));}
        FrameLayout track=new FrameLayout(this);track.setBackground(grad(day?0x38000000:0x50ffffff,day?0x38000000:0x50ffffff,2));
        played=new android.graphics.drawable.ClipDrawable(grad(light,accent,2),Gravity.START,android.graphics.drawable.ClipDrawable.HORIZONTAL);
        View line=new View(this);line.setBackground(played);track.addView(line);l.addView(track,-1,u(4));
        LinearLayout time=group(true);
        positionText=txt("",16,light,true);remainingText=txt("",16,muted,false);
        time.addView(positionText);loadingText=txt("",15,muted,false);loadingText.setGravity(Gravity.CENTER);
        stretch(time,loadingText);time.addView(remainingText);l.addView(time,-1,u(32));
        LinearLayout strip=group(true);strip.setGravity(Gravity.CENTER);
        String[] names={"−10 s","▶  "+Words.text(R.string.ui_play_54),"Ⅱ  "+Words.text(R.string.sound_pause),"+10 s","Info",Words.text(R.string.sound_track)};
        buttons=new TextView[names.length];
        for(int i=0;i<names.length;i++){
            int action=i;TextView v=txt(names[i],15,light,true);buttons[i]=v;
            v.setAutoSizeTextTypeUniformWithConfiguration(u(10),u(15),1,android.util.TypedValue.COMPLEX_UNIT_PX);
            if(i==5&&!multiAudio)v.setVisibility(View.GONE);
            v.setGravity(Gravity.CENTER);v.setOnClickListener(t->controlAction(action));v.setFocusable(false);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(u(i==5?152:i==1?134:110),RemoteHint.height(this,40));
            lp.setMargins(u(5),0,u(5),0);strip.addView(v,lp);
        }
        l.addView(strip,-1,u(54));
        paintControls();transportTick.run();if(opening)appearInfo();armTransport();
    }
    void armTransport(){
        ui.removeCallbacks(hide);
        if(page.equals("transport")&&!loading()&&holdKey==0)ui.postDelayed(hide,n("seconds",5)*1000L);
    }
    void updatePosition(){
        long p=position(),length=duration();
        positionText.setText(clock(p));
        remainingText.setText(length>0?"−"+clock(Math.max(0,length-p)):"");
        played.setLevel(length>0?Nav.progress(0,length,p)*10:0);
        loadingText.setText(loading()?message:pausedByUser?Words.text(R.string.ui_paused_234):replayWindow()?Words.text(R.string.ui_duration_from_epg_235):"");
    }
    void transportLegends(){
        LinearLayout row=playbackHints;
        if(row==null)return;
        row.removeAllViews();
        if(page.equals("movieDetail")){
            row.addView(hint(Key.UP,Words.text(R.string.ui_up_48)));gap(row);row.addView(hint(Key.DOWN,Words.text(R.string.ui_down_49)));
            space(row);row.addView(hint(Key.OK,Words.text(R.string.ui_close_17)));space(row);
            row.addView(hint(Key.LEFT,Words.text(R.string.ui_page_up_236)));gap(row);row.addView(hint(Key.RIGHT,Words.text(R.string.ui_page_down_237)));
        }else if(control>=0){
            row.addView(hint(Key.LEFT,Words.text(R.string.ui_back_31)));gap(row);row.addView(hint(Key.RIGHT,Words.text(R.string.ui_continue_238)));
            space(row);row.addView(hint(Key.OK,Words.text(R.string.ui_execute_239)));space(row);
            row.addView(hint(Key.UP,Words.text(R.string.ui_exit_controls_240)));
        }else{
            row.addView(hint(Key.OK,Words.text(R.string.label_details)));gap(row);row.addView(hint(Key.DOWN,Words.text(R.string.ui_controls_241)));
            space(row);row.addView(hint(Key.LEFT,Words.text(R.string.ui_rewind_242)));gap(row);row.addView(hint(Key.RIGHT,Words.text(R.string.ui_fast_forward_243)));
        }
    }
    void paintControls(){
        if(buttons==null)return;
        for(int i=0;i<buttons.length;i++){
            boolean on=i==control;
            boolean current=i==(pausedByUser?2:1);
            buttons[i].setBackground(rowPaint(RowTone.state(on,current,RowTone.BUTTON)));
        }
        transportLegends();updatePosition();armTransport();
    }
    void setPlaying(boolean play){
        if(movie==null||loading())return;
        if(exo!=null){if(play)exo.play();else exo.pause();}
        else if(vlc!=null){if(play)vlc.play();else vlc.pause();}
        pausedByUser=!play;remember();armCheckpoint();
        if(!inTransport())transport();
        else{if(control>=0)control=play?2:1;paintControls();}
    }
    void togglePause(){setPlaying(pausedByUser);}
    void controlAction(int i){
        switch(i){
            case 0:skipMovie(-1,0);break;
            case 1:setPlaying(true);break;
            case 2:setPlaying(false);break;
            case 3:skipMovie(1,0);break;
            case 4:renderTransport(!page.equals("movieDetail"),-1);break;
            case 5:audioMenu();break;
        }
    }
    long pendingSeek=-1,seekStamp;
    void skipMovie(int direction,int repeats){
        if(loading())return;
        long now=SystemClock.elapsedRealtime();
        long from=now-seekStamp<900&&pendingSeek>=0?pendingSeek:position();
        long limit=seekLimit();
        if(replayWindow()&&limit<=0)return;
        pendingSeek=Playback.jump(from,limit,direction,repeats);seekStamp=now;
        if(replayWindow())pendingSeek=ReplayRules.seekable(pendingSeek,windowOffset,limit);
        seek(pendingSeek);
        if(!inTransport())transport();
        else{updatePosition();armTransport();}
        positionText.setText(clock(pendingSeek));
    }
    void movieOK(){
        if(!inTransport())transport();
        else if(control>=0)controlAction(control);
        else if(page.equals("transport"))renderTransport(true,-1);
        else fadeOut();
    }
    void movieArrow(int dx,int dy,int repeats){
        if(!inTransport())transport();
        if(page.equals("movieDetail")){if(dy!=0)readBy(dy,false);else readBy(dx,true);return;}
        if(dy<0){if(control>=0){control=-1;paintControls();}else renderTransport(true,-1);return;}
        if(dy>0){control=pausedByUser?1:2;paintControls();return;}
        if(control>=0){control=Math.max(0,Math.min(multiAudio?buttons.length-1:4,control+dx));paintControls();}
        else skipMovie(dx,repeats);
    }
    void seek(long ms){
        long limit=seekLimit();
        if(replayWindow()&&limit<=0)return;
        long target=replayWindow()?ReplayRules.seekable(ms,windowOffset,limit):Math.max(0,limit>0?Math.min(limit-1000,ms):ms);
        if(exo!=null)exo.seekTo(Math.max(0,target+windowOffset));else if(vlc!=null)vlc.setTime(target);
        if(replayWindow())armCheckpoint();
    }
    void leaveMovie(){if(useNativePlayer){returnFromNative();return;}boolean archive=online==null;tune(channel);if(archive)drawArchive();}
    void restartPlayer(){
        if(movie==null)tune(channel);
        else if(online!=null){stopPlayback();startOnline();}
        else{remember();playRecording(movie,resumeMs);}
    }
    void swap(){if(zidooDevice)return;pickPlayer(1-engine);restartPlayer();}
    void backToVideo(){
        if(useNativePlayer){if(page.equals("menu"))finish();else menu();return;}
        if(exo==null&&vlc==null&&ticketTask==null&&deferredTune==null&&deferredOpen==null&&retryStream==null)tune(channel);
        else info();
    }
    String stationLabel(int i){
        Server.Station item=server.stations.get(i);
        return item.number.label(numberMode,i,item.name);
    }
    int libMode=-1;
    void picture(){
        if(zidooDevice){menu();return;}
        panel("picture",Words.text(R.string.ui_compare_video_output_244),stationLabel(channel)+"   ·   "+friendly(profile),840);
        TextView current=action("Media3",()->{pickPlayer(0);tune(channel);});
        if(engine==0)trackRow(current,true,RowTone.PLAIN);
        for(int i=0;i<Picture.MODES.length;i++){
            int mode=i;boolean on=engine==1&&n("pictureMode",0)==i;
            TextView v=action("LibVLC    ·    "+(new String[]{Words.text(R.string.ui_automatic_271),Words.text(R.string.ui_android_direct_399),Words.text(R.string.ui_opengl_es_hardware_400),Words.text(R.string.ui_opengl_es_software_401),Words.text(R.string.ui_as_in_0_1_0_402)})[i],()->{
                save("pictureMode",mode);pickPlayer(1);tune(channel);
            });
            if(on){trackRow(v,true,RowTone.PLAIN);current=v;}
        }
        body.addView(label(Words.text(R.string.ui_for_colour_problems_compare_android__245),14,muted,false));
        current.requestFocus();
    }
    private String versionLabel(){
        return BuildConfig.VERSION_NAME+" · Build "+BuildConfig.VERSION_CODE;
    }
    private String productVersion(){return "JusTVH "+versionLabel();}
    private LinearLayout brandHeading(String title,boolean compact) {
        LinearLayout row=group(true);
        row.setPadding(u(6),0,u(6),0);
        ImageView logo=new ImageView(this);
        logo.setImageResource(getApplicationInfo().icon);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        logo.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View view,Outline outline){
                outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),u(10));
            }
        });
        logo.setClipToOutline(true);
        int size=u(compact?42:38);
        row.addView(logo,size,size);
        TextView name=txt(title,compact?26:25,light,true);
        name.setPadding(u(12),0,u(6),0);
        stretch(row,name);
        TextView version=txt(versionLabel(),14,muted,true);
        version.setPadding(u(11),0,u(11),0);
        version.setGravity(Gravity.CENTER);
        version.setBackground(new PanelPaint(u(14),day?0x13144176:0x18b6dafe));
        row.addView(version,-2,u(28));
        return row;
    }
    private void separator(LinearLayout parent,int inset,int before,int after){
        View line=new View(this);
        line.setBackgroundColor(day?0x26114477:0x31a8d7ff);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Math.max(1,u(1)));
        lp.setMargins(u(inset),u(before),u(inset),u(after));parent.addView(line,lp);
    }
    private void addStationHeading(LinearLayout sheet){
        Show now=current(channel);
        boolean hasTitle=now!=null&&!now.title.isEmpty();
        LinearLayout context=group(true);
        context.setPadding(u(16),0,u(12),0);
        ImageView live=new ImageView(this);
        live.setImageDrawable(new MenuIcon(Kind.SIGNAL,u(22),accent));
        live.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        context.addView(live,u(22),u(22));
        LinearLayout captions=group(false);
        captions.setPadding(u(10),0,0,0);
        captions.addView(txt(stationLabel(channel),17,accent,true),-1,u(23));
        if(hasTitle)captions.addView(txt(now.title,15,muted,false),-1,u(21));
        stretch(context,captions);
        sheet.addView(context,-1,u(hasTitle?59:40));
    }
    TextView menuItem(LinearLayout list,Kind icon,String title,Runnable run) {
        boolean category=page.equals("settings")||page.equals("sub");
        boolean main=page.equals("menu");
        int size=category?17:main?19:18;
        TextView row=txt(title,size,light,true);
        int iconSize=category?21:23;
        MenuIcon symbol=new MenuIcon(icon,u(iconSize),accent);
        MenuIcon arrow=new MenuIcon(Kind.NEXT,u(16),day?0xff416483:0xffa6c1dc);
        row.setCompoundDrawables(symbol,null,arrow,null);
        row.setCompoundDrawablePadding(u(category?10:14));
        row.setPadding(u(category?12:15),0,u(12),0);
        row.setAutoSizeTextTypeUniformWithConfiguration(u(13),u(size),1,android.util.TypedValue.COMPLEX_UNIT_PX);
        row.setFocusable(true);
        row.setOnClickListener(v->run.run());
        trackRow(row,false,RowTone.PLAIN);
        slot(list,row,category?44:main?49:47);
        return row;
    }

    private final LeftPress leftPress=new LeftPress();
    private final Runnable heldLeft=()->finishLeft(SystemClock.uptimeMillis(),false,true);
    private void cancelLeft(){ui.removeCallbacks(heldLeft);leftPress.cancel();}
    private void finishLeft(long when,boolean up,boolean valid){
        int action=leftPress.handle(when,epoch,up,valid&&audioLeftContext()&&smartPopup==null&&hasWindowFocus());
        if(action==LeftPress.MENU){if(page.equals("detail"))arrow(KeyEvent.KEYCODE_DPAD_LEFT,0);else menu();}
        if(action==LeftPress.AUDIO)audioMenu();
    }
    private boolean audioFromMenu;
    void closeAudio(boolean cancel){
        if(cancel&&audioFromMenu){menu();return;}
        if(movie!=null)renderTransport(false,multiAudio?5:4);else clear();
    }
    void audioMenu(){
        if(!active||server==null||loading()||(exo==null&&vlc==null)){
            note(Words.text(R.string.sound_unavailable));return;
        }
        final int stamp=epoch;
        final ArrayList<AudioChoices> list;
        try{list=AudioChoices.list(exo,vlc);}
        catch(RuntimeException e){note(Words.text(R.string.sound_unavailable));return;}
        showAudioChoice(list.size()>1);
        if(!multiAudio){note(Words.text(R.string.sound_unavailable));return;}
        audioFromMenu=page.equals("menu");
        panel("audio",Words.text(R.string.sound_track),movie==null?stationLabel(channel):movie.title,660);
        TextView focus=null;
        boolean unavailable=false;
        for(int i=0;i<list.size();i++){
            AudioChoices entry=list.get(i);
            String label=(entry.selected?"✓  ":"")+(i+1)+"   ·   "+(entry.name.isEmpty()?Words.text(R.string.sound_track):entry.name);
            if(!entry.available){
                unavailable=true;
                body.addView(label(label+"   ·   "+Words.text(R.string.sound_unsupported),16,muted,false));
                continue;
            }
            TextView row=action(label,()->{
                if(!active||epoch!=stamp||!page.equals("audio"))return;
                boolean changed=false;
                try{changed=entry.apply(exo,vlc,wantedDelay());if(changed)checkDelaySoon();}catch(RuntimeException ignored){}
                closeAudio(false);
                if(!changed)note(Words.text(R.string.sound_changed));
            });
            row.setMaxLines(2);row.setEllipsize(TextUtils.TruncateAt.END);
            trackRow(row,entry.selected,RowTone.PLAIN);
            if(focus==null||entry.selected)focus=row;
        }
        if(unavailable&&movie==null&&exo!=null&&!zidooDevice&&!directPlayer){
            TextView other=action(Words.text(R.string.ui_test_with_222)+"LibVLC"+Words.text(R.string.ui__223),()->{
                if(epoch!=stamp||!active||!page.equals("audio"))return;
                // Session only. Never change the saved preference on this test.
                userPickedPlayer=false;compatibilityPlayer=true;engine=1;
                tune(channel);
            });
            if(focus==null)focus=other;
        }
        if(focus==null)focus=action(Words.text(R.string.ui_back_31),()->closeAudio(true));
        focus.requestFocus();
    }

    void menu() {
        clear();
        page="menu";startPanelIdle(SystemClock.uptimeMillis());updateAudioChoice();
        LinearLayout sheet=group(false);
        panelSurface(sheet);
        sheet.setPadding(u(17),u(15),u(17),u(14));
        LinearLayout footer=outside(sheet,u(386),-2,Gravity.START|Gravity.CENTER_VERTICAL,u(42));
        sheet.addView(brandHeading("JusTVH",true),-1,u(50));
        separator(sheet,8,11,3);
        addStationHeading(sheet);
        cycleRows=sheet;
        TextView live=menuItem(sheet,Kind.TV,Words.text(R.string.ui_live_tv_246),this::channels);
        menuItem(sheet,Kind.GUIDE,Words.text(R.string.ui_guide_247),this::programMenu);
        menuItem(sheet,Kind.RECORDINGS,Words.text(R.string.ui_recordings_225),()->library(0,this::menu));
        audioMenuItem=menuItem(sheet,Kind.AUDIO,Words.text(R.string.sound_track),this::audioMenu);
        audioMenuItem.setVisibility(multiAudio?View.VISIBLE:View.GONE);
        if(syncAvailable())menuItem(sheet,Kind.SYNC,Words.text(R.string.z9x_delay),this::openSync);
        if(!useNativePlayer)menuItem(sheet,Kind.SLEEP,Words.text(R.string.ui_sleep_timer_201),this::sleepMenu);
        separator(sheet,12,5,5);
        menuItem(sheet,Kind.SETTINGS,Words.text(R.string.ui_settings_248),()->settings(section));
        footer.addView(hint(Key.OK,Words.text(R.string.ui_open_249)));
        space(footer);
        footer.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));
        live.requestFocus();
        appear((View)sheet.getParent());
    }

    void programMenu() {
        panel("programMenu",Words.text(R.string.ui_guide_247),stationLabel(channel),600);
        menuItem(body,Kind.GUIDE,Words.text(R.string.ui_now_and_next_250),this::grid).requestFocus();
        menuItem(body,Kind.SEARCH,Words.text(R.string.ui_search_guide_39),()->search("",0,this::programMenu));
        menuItem(body,Kind.TIMER,Words.text(R.string.ui_prime_time_20_15_38),()->{grid();jump(true);});
        menuItem(body,Kind.TV,Words.text(R.string.ui_recent_channels_113),this::history);
        menuItem(body,Kind.TIMER,Words.text(R.string.ui_timers_reminders_120),this::alarmList);
        menuItem(body,Kind.RECORDINGS,Words.text(R.string.ui_series_rules_96),this::rules);
        menuItem(body,Kind.CHANNELS,Words.text(R.string.ui_channel_schedule_251),()->{
            nav.open(channel);
            openSchedule(channel,this::programMenu);
        });
        if(n("restart",0)>0){
            programReplay=menuItem(body,Kind.PLAYER,Words.text(R.string.ui_start_over_18),this::startOffer);
            updateReplayControls();
            if(!loading())checkOffer();
        }
    }

    String[] sections;
    private java.text.DateFormat localFormat(String skeleton){
        return new java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Words.locale,skeleton),Words.locale);
    }
    void applyLanguage(){
        Words.init(this,n("uiLanguage",0));
        root.setLayoutDirection(TextUtils.getLayoutDirectionFromLocale(Words.locale));
        timeFmt=localFormat(android.text.format.DateFormat.is24HourFormat(this)?"Hm":"hm");
        dayFmt=localFormat("EEEMMd");
        dateFmt=localFormat("yyyyMMdd");
        message="";
        if(server!=null)server.nav.renameAll(Words.text(R.string.all_channels));
        sections=new String[]{Words.text(R.string.ui_connection_193),Words.text(R.string.ui_playback_252),Words.text(R.string.ui_interface_253),Words.text(R.string.ui_channels_bouquets_254),
            Words.text(R.string.ui_guide_catch_up_255),Words.text(R.string.ui_recording_schedule_256),Words.text(R.string.ui_remote_control_257),Words.text(R.string.label_smart),Words.text(R.string.ui_about_justvh_258)};
    }
    static final Kind[] sectionIcons={Kind.NETWORK,Kind.PLAYER,Kind.SCREEN,Kind.CHANNELS,Kind.MEDIA,Kind.TIMER,Kind.REMOTE,Kind.HOME,Kind.INFO};
    int section;

    void settings(int focus) {
        section=focus;
        showSettings(false,0);
    }

    void submenu(int focus) {
        showSettings(true,focus);
    }

    void showSettings(boolean editing,int focus) {
        clear();
        page=editing?"sub":"settings";startPanelIdle(SystemClock.uptimeMillis());
        LinearLayout sheet=group(false);
        panelSurface(sheet);
        sheet.setPadding(u(18),u(10),u(18),u(16));
        LinearLayout footer=outside(sheet,u(1000),u(Overlay.PANEL),Gravity.CENTER,0);
        sheet.addView(brandHeading(Words.text(R.string.ui_justvh_settings_259),false),-1,u(54));
        separator(sheet,6,1,10);
        LinearLayout columns=group(true);
        stretch(sheet,columns);
        LinearLayout categories=group(false);
        categories.setPadding(u(6),0,u(6),0);
        categories.setBackground(insetSurface());
        columns.addView(categories,u(326),-1);
        for(int i=0;i<sections.length;i++) {
            int index=i;
            TextView category=menuItem(categories,sectionIcons[i],sections[i],()->{
                section=index;
                submenu(0);
            });
            category.setFocusable(!editing);
            if(editing && section==i)trackRow(category,true,RowTone.PLAIN);
        }

        LinearLayout right=group(false);
        right.setPadding(u(22),0,0,0);
        columns.addView(right,new LinearLayout.LayoutParams(0,-1,1));
        TextView sectionName=txt(sections[section],22,light,true);
        sectionName.setPadding(u(15),0,u(6),0);
        right.addView(sectionName,-1,u(44));
        separator(right,14,0,5);
        scroll=new RemoteHint.Scroll(this);
        scroll.setPadding(0,0,u(24),0);
        scroll.setFocusable(false);
        if(!editing)scroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        stretch(right,scroll);
        body=group(false);
        body.setGravity(Gravity.TOP);
        scroll.addView(body);
        populateSettings(sheet,footer);
        if(editing)cycleRows=body;
        footer.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));
        space(footer);
        if(editing && section==1&&!useNativePlayer) {
            footer.addView(badge(Words.text(R.string.ui_output_changes_apply_to_the_next_str_260),14),-2,u(Overlay.PILL));
            space(footer);
        }
        if(editing && section==4 && n("restart",0)>0){
            footer.addView(hint(Key.PLAY,Words.text(R.string.ui_start_over_in_live_tv_261)));space(footer);
        }
        footer.addView(hint(Key.OK,editing?Words.text(R.string.ui_select_65):Words.text(R.string.ui_open_249)));
        if(editing){
            int index=MenuCycle.next(body.getChildCount(),focus-1,1,i->menuTarget(body.getChildAt(i)));
            if(index>=0)body.getChildAt(index).requestFocus();
        }else categories.getChildAt(section).requestFocus();
    }

    void setting(String title,String value,Delta change) {
        setting(title,value,(label,delta)->change.step(delta));
    }
    interface ValueChange { void step(TextView label,int delta); }
    void setting(String title,String value,ValueChange change) {
        LinearLayout row=group(true);
        row.setPadding(u(8),0,u(10),0);
        TextView name=txt(title,17,light,false);
        TextView selected=txt(value,17,accent,true);
        selected.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        selected.setMaxWidth(u(250));
        for(TextView v:new TextView[]{name,selected}){
            v.setAutoSizeTextTypeUniformWithConfiguration(u(11),u(17),1,android.util.TypedValue.COMPLEX_UNIT_PX);
        }
        stretch(row,name);
        row.addView(selected);
        row.setFocusable(true);
        row.setOnClickListener(v->change.step(selected,1));
        trackRow(row,false,RowTone.PLAIN);
        row.setOnKeyListener((v,key,e)->{
            if(key!=KeyEvent.KEYCODE_DPAD_LEFT && key!=KeyEvent.KEYCODE_DPAD_RIGHT)return false;
            if(e.getAction()==KeyEvent.ACTION_DOWN)change.step(selected,key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1);
            return true;
        });
        slot(body,row,45);
    }

    void choice(String key,String label,String... values){
        int i=body.getChildCount(),v=Math.floorMod(n(key,0),values.length);
        setting(label,values[v],d->{
            int x=Math.floorMod(v+d,values.length);
            if(key.equals("bootStart") && x==1 && !BootReceiver.permitted(this)) {
                try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName()))); }
                catch(RuntimeException e) { note(Words.text(R.string.boot_permission_missing)); }
                return;
            }
            save(key,x);
            if(key.equals("bootStart"))BootReceiver.sync(this);
            if(key.equals("smartEnabled"))syncSmart();
            if(key.equals("restart")){resetOffer();checkOffer();}
            if(key.equals("numberMode"))numberMode=x;
            if(key.equals("theme"))colors();
            if(key.equals("uiLanguage"))applyLanguage();
            if(key.equals("hideAll")){
                String old=nav.groups.get(nav.active).key;
                nav.configure(x==1,channel,old);
                if(x==1&&!nav.onlyBouquets())note(Words.text(R.string.ui_no_bouquet_available_all_channels_re_262));
                if(nav.groups.get(nav.active).position(channel)>=0)
                    prefs.edit().putString("group",nav.groups.get(nav.active).key).apply();
            }
            submenu(i);
        });
    }
    private void idleSetting(String key,int label){
        int index=body.getChildCount();
        int seconds=PanelIdle.valid(n(key,PanelIdle.DEFAULT));
        String value=seconds==0?Words.text(R.string.ui_off_98):seconds+Words.text(R.string.ui_sec_286);
        setting(Words.text(label),value,delta->{
            save(key,PanelIdle.next(seconds,delta));
            submenu(index);
        });
    }
    void range(String key,String label,int def,int min,int max,int step,String unit){
        int i=body.getChildCount(),v=n(key,def);
        boolean audio=key.equals("audioDelay")||key.equals("ddStereo")||key.equals("ddSurround");
        String value=audio && v!=0 ? Math.abs(v)+unit+(v>0?Words.text(R.string.ui_later_263):Words.text(R.string.ui_earlier_264)) : v+unit;
        setting(label,value,d->{
            int x=v+d*step;
            if(audio)x=Math.min(max,Math.max(min,x));
            save(key,x<min?max:x>max?min:x);
            if(audio&&vlc!=null){
                if(!applyDelay())note(Words.text(R.string.ui_change_not_confirmed_109));
                checkDelaySoon();
            }
            submenu(i);
        });
    }
    void populateSettings(LinearLayout sheet,LinearLayout footer) {
        switch(section){
            case 0:
                action(Words.text(R.string.ui_server_and_sign_in_265)+read("name",""),()->setup(""));
                action(Words.text(R.string.ui_streaming_profile_266)+friendly(profile),()->options(server,profile));
                action(Words.text(R.string.phone_open),()->openPhone(()->{section=0;submenu(2);}));
                break;
            case 1:
                if(zidooDevice){
                    setting(Words.text(R.string.label_player),deviceChoice(),d->{
                        int next=Math.floorMod(deviceMode()+d,3);
                        if(next==1&&!nativeInstalled)next=Math.floorMod(next+d,3);
                        save("zidooMode",next);tune(channel);
                    });
                    if(useNativePlayer){
                        action(ZidooPlayer.NAME+"   ·   "+Words.text(R.string.ui_watch_live_132),()->tune(channel));
                        body.addView(label(Words.text(R.string.zidoo_help),16,muted,false));
                    }
                    body.addView(label(codecs.summary(),14,muted,false));
                    if(useNativePlayer)break;
                }else{
                    setting(Words.text(R.string.label_player),selectedPlayer(),d->swap());
                    if(!runningPlayer().isEmpty()&&!runningPlayer().equals(engineName()))
                        body.addView(label(Words.text(R.string.ui_active_100)+" · "+runningPlayer(),14,muted,false));
                    action(Words.text(R.string.ui_compare_video_output_media3_libvlc_267),this::picture);
                    choice("pictureMode",Words.text(R.string.ui_libvlc_video_output_268),new String[]{Words.text(R.string.ui_automatic_271),Words.text(R.string.ui_android_direct_399),Words.text(R.string.ui_opengl_es_hardware_400),Words.text(R.string.ui_opengl_es_software_401),Words.text(R.string.ui_as_in_0_1_0_402)});
                }
                choice("deint",Words.text(R.string.label_deinterlace),new String[]{Words.text(R.string.ui_player_default_403),Words.text(R.string.ui_off_98),Words.text(R.string.ui_automatic_271),Words.text(R.string.ui_yadif_2_404),Words.text(R.string.ui_yadif_405),Words.text(R.string.ui_bob_406),Words.text(R.string.ui_linear_407),Words.text(R.string.ui_blend_408)});
                range("buffer",Words.text(R.string.ui_libvlc_network_buffer_269),Zap.BUFFER_MS,100,3000,100," ms");
                choice("output",Words.text(R.string.ui_libvlc_audio_output_270),Words.text(R.string.ui_automatic_271),"PCM",Words.text(R.string.label_passthrough));
                range("audioDelay",Words.text(R.string.ui_libvlc_audio_video_sync_272),0,-2000,2000,25," ms");
                if(zidooDevice&&n("output",0)==2){
                    range("ddStereo",Words.text(R.string.z9x_trim)+" · DD 2.0",0,-2000,2000,25," ms");
                    range("ddSurround",Words.text(R.string.z9x_trim)+" · DD 5.1",0,-2000,2000,25," ms");
                }
                choice("audioLang",Words.text(R.string.ui_audio_language_273),Words.streamLanguages());
                choice("subLang",Words.text(R.string.ui_subtitle_language_274),Words.streamLanguages());
                choice("subtitles",Words.text(R.string.ui_subtitles_275),Words.text(R.string.ui_off_98),Words.text(R.string.ui_automatic_271));
                choice("stats",Words.text(R.string.ui_show_start_time_and_player_276),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                if(!miTv||engine==0){
                    choice("reuseLive",Words.text(R.string.reuse_player),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                    body.addView(label(Words.text(R.string.zap_help),14,muted,false));
                }
                action(Words.text(R.string.ui_restart_with_these_settings_277),()->tune(channel));break;
            case 2:
                choice("bootStart",Words.text(R.string.boot_start),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                if(!BootReceiver.permitted(this)) body.addView(label(Words.text(R.string.boot_permission_missing),14,muted,false));
                choice("uiLanguage",Words.text(R.string.ui_language_278),Words.menuLanguages());
                choice("theme",Words.text(R.string.ui_colour_scheme_279),Words.text(R.string.ui_dark_280),Words.text(R.string.ui_light_281),Words.text(R.string.language_system));
                setting(Words.text(R.string.ui_interface_transparency_282),transparency()+" %",(label,delta)->{
                    int old=transparency(),next=Math.max(0,Math.min(60,old+delta));
                    if(next==old)return;
                    save("transparency",next);
                    label.setText(Words.format(R.string.percentage,next));
                    sheet.setBackground(glass());
                    for(int i=0;i<footer.getChildCount();i++){
                        View v=footer.getChildAt(i);
                        if(v instanceof RemoteHint)((RemoteHint)v).refreshTone();
                    }
                });
                choice("still",Words.text(R.string.ui_animations_283),Words.text(R.string.ui_on_97),Words.text(R.string.ui_off_98));
                choice("autoRead",Words.text(R.string.ui_automatic_scrolling_284),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                range("autoReadDelay",Words.text(R.string.ui_start_scrolling_after_285),5,1,60,1,Words.text(R.string.ui_sec_286));
                setting(Words.text(R.string.ui_scroll_speed_287),new String[]{Words.text(R.string.ui_slow_288),Words.text(R.string.ui_medium_289),Words.text(R.string.ui_fast_290)}[Math.max(0,Math.min(2,n("autoReadSpeed",1)))],(label,delta)->{
                    int next=Math.floorMod(n("autoReadSpeed",1)+delta,3);save("autoReadSpeed",next);
                    label.setText(new String[]{Words.text(R.string.ui_slow_288),Words.text(R.string.ui_medium_289),Words.text(R.string.ui_fast_290)}[next]);
                });
                range("seconds",Words.text(R.string.ui_info_bar_291),5,1,30,1,Words.text(R.string.ui_sec_286));
                range("fade",Words.text(R.string.ui_fade_duration_292),600,100,2000,100," ms");
                range("listSec",Words.text(R.string.ui_hide_channel_list_after_293),15,5,120,5,Words.text(R.string.ui_sec_286));
                idleSetting(PanelIdle.MENU,R.string.hide_menu_after);
                idleSetting(PanelIdle.EPG,R.string.hide_epg_after);
                choice("textLogos",Words.text(R.string.ui_channel_logos_294),"TVHeadend",Words.text(R.string.ui_short_name_295));
                choice("logoPlate",Words.text(R.string.ui_logo_background_296),Words.text(R.string.ui_automatic_271),Words.text(R.string.label_transparent),Words.text(R.string.ui_light_281),Words.text(R.string.ui_dark_280));
                action(Words.text(R.string.ui_clear_logo_cache_297),()->{logos.clear();note(Words.text(R.string.ui_logo_cache_cleared_298));});break;
            case 3:
                if(nav.canHide()){
                    // 0 includes the synthetic group, 1 hides it. Preserve existing installs.
                    choice("hideAll",Words.text(R.string.ui_channel_list_224),Words.text(R.string.group_all),Words.text(R.string.group_only));
                }else{
                    setting(Words.text(R.string.ui_channel_list_224),Words.text(R.string.all_channels),
                        delta->note(Words.text(R.string.ui_no_bouquet_available_all_channels_re_262)));
                }
                choice("side",Words.text(R.string.list_layout),Words.text(R.string.layout_centre),Words.text(R.string.ui_side_panel_like_tvos_300));
                choice("denseRows",Words.text(R.string.ui_visible_channels_301),"10","12");
                choice("hideCount",Words.text(R.string.ui_show_channel_count_in_bouquet_302),Words.text(R.string.ui_on_97),Words.text(R.string.ui_off_98));
                choice("numberMode",Words.text(R.string.ui_channel_numbers_303),new String[]{Words.text(R.string.ui_from_tvheadend_409),Words.text(R.string.ui_sequential_from_1_410),Words.text(R.string.ui_hide_411)});
                choice("cross",Words.text(R.string.ui_at_end_of_bouquet_304),Words.text(R.string.ui_stay_in_bouquet_305),Words.text(R.string.ui_switch_bouquet_306));
                range("digitWait",Words.text(R.string.ui_digit_entry_timeout_307),1600,400,4000,200," ms");
                body.addView(label(Words.text(nav.canHide()?R.string.group_help:R.string.ui_the_full_list_stays_available_withou_308),14,muted,false));
                break;
            case 4:
                choice("guideScale",Words.text(R.string.guide_span),"3 h","2 h","4 h","6 h");
                choice("restart",Words.text(R.string.ui_start_over_18),Words.text(R.string.ui_off_98),Words.text(R.string.ui_tvh_links_only_309),Words.text(R.string.ui_tvh_catch_up_310),Words.text(R.string.ui_individual_videos_only_311));
                body.addView(label(Words.text(R.string.ui_the_configured_playback_action_resta_312),14,muted,false));
                body.addView(label(Words.text(R.string.ui_late_matches_appear_at_the_top_left__313),14,muted,false));
                body.addView(label(Words.text(R.string.ui_search_sends_channel_title_and_any_e_314),14,muted,false));
                range("refresh",Words.text(R.string.ui_refresh_guide_315),60,30,300,30,Words.text(R.string.ui_sec_286));
                range("days",Words.text(R.string.guide_days),7,1,14,1,Words.text(R.string.ui_days_316));break;
            case 6:
                if(zidooDevice){
                    setting(Words.text(R.string.play_button),Words.text(playKey()==2?R.string.ui_no_play_button_hold_right_319:R.string.ui_with_play_button_317),
                        delta->{save("simpleRemote",playKey()==2?0:2);submenu(0);});
                    body.addView(label(Words.text(R.string.z9x_audio_help),14,muted,false));
                }else{
                    body.addView(label(Words.text(R.string.sound_help),14,muted,false));
                    choice("simpleRemote",Words.text(R.string.play_button),Words.text(R.string.ui_with_play_button_317),Words.text(R.string.ui_no_play_button_red_318),Words.text(R.string.ui_no_play_button_hold_right_319));
                }
                choice("toggleZero",Words.text(R.string.ui_last_channel_key_0_320),Words.text(R.string.ui_on_97),Words.text(R.string.ui_off_98));
                choice("toggleRemote",Words.text(R.string.ui_last_channel_alternative_key_321),Words.text(R.string.ui_off_98),Words.text(R.string.ui_hold_down_322));
                body.addView(label(Words.text(R.string.ui_press_up_or_down_to_change_channels__323),14,muted,false));
                body.addView(label(Words.text(R.string.ui_press_red_or_hold_right_for_playback_324),14,muted,false));break;
            case 7:
                choice("smartEnabled",Words.text(R.string.ui_smart_home_events_325),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                if(flag("smartEnabled")){
                    range("smartMax",Words.text(R.string.ui_maximum_display_time_326),30,5,300,5,Words.text(R.string.ui_sec_286));
                    choice("smartMode",Words.text(R.string.ui_display_327),Words.text(R.string.ui_automatic_live_photo_text_328),Words.text(R.string.ui_text_only_329),Words.text(R.string.ui_photo_text_330));
                    choice("smartPosition",Words.text(R.string.label_position),Words.text(R.string.ui_top_right_331),Words.text(R.string.ui_top_left_332),Words.text(R.string.ui_bottom_right_333),Words.text(R.string.ui_bottom_left_334));
                    range("smartWidth",Words.text(R.string.ui_window_width_335),30,20,40,5," %");
                    choice("smartAspect",Words.text(R.string.ui_camera_aspect_ratio_336),Words.text(R.string.ui_automatic_271),"4:3","16:9");
                    choice("smartAudio",Words.text(R.string.ui_camera_audio_337),Words.text(R.string.ui_off_98),Words.text(R.string.ui_on_97));
                    body.addView(label(Words.text(R.string.ui_http_post_event_port_8765_trusted_la_338),14,muted,false));
                    body.addView(label(Words.text(R.string.ui_access_token_339)+smartToken().length()+Words.text(R.string.ui_characters_340),14,muted,false));
                    tokenAction("Node-RED · Basic Auth",this::nodeRedAuth);
                    tokenAction(Words.text(R.string.ui_show_qr_code_341),this::showTokenQr);
                    tokenAction(Words.text(R.string.ui_copy_token_342),this::copySmartToken);
                    tokenAction(Words.text(R.string.ui_generate_new_token_343),this::rotateSmartToken);
                }break;
            case 8:
                action(Words.text(R.string.ui_credits_and_project_information_344),()->aboutText(R.string.ui_about_justvh_258));
                action(Words.text(R.string.ui_open_source_licences_345),()->aboutText(R.string.ui_open_source_licences_345));
                action(Words.text(R.string.privacy_title),()->aboutText(R.string.privacy_title));
                body.addView(label(productVersion(),17,light,true));
                body.addView(label(Words.text(R.string.ui_tvheadend_client_for_android_tv_and__346),14,muted,false));
                break;
            case 5:
                range("pre",Words.text(R.string.ui_start_padding_141),0,0,120,1,Words.text(R.string.ui_min_5));
                range("post",Words.text(R.string.ui_end_padding_142),0,0,180,1,Words.text(R.string.ui_min_5));
                int pri=n("pri",6);
                setting(Words.text(R.string.ui_priority_143),priority(pri),d->{save("pri",Math.floorMod(pri+d,7));submenu(2);});
                String config=prefs.getString("dvrConfig","");
                setting(Words.text(R.string.ui_recording_profile_144),configLabel(config),d->{prefs.edit().putString("dvrConfig",nextConfig(config,d,true)).apply();submenu(3);});break;
        }
    }
    void aboutText(int titleId){
        clear();page="aboutText";
        LinearLayout sheet=group(false);panelSurface(sheet);
        sheet.setPadding(u(28),u(20),u(28),u(18));
        LinearLayout footer=outside(sheet,u(1000),u(Overlay.PANEL),Gravity.CENTER,0);
        sheet.addView(txt(Words.text(titleId),26,light,true),-1,u(52));
        ScrollView reader=new ScrollView(this);reader.setFocusable(true);
        reader.setPadding(0,0,u(20),0);stretch(sheet,reader);
        String content;
        if(titleId==R.string.ui_open_source_licences_345){
            try(java.io.InputStream in=getAssets().open("third-party-notices.txt");
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int count;
                while((count=in.read(buf))!=-1)out.write(buf,0,count);
                content=out.toString("UTF-8");
            }catch(java.io.IOException e){content=Words.text(R.string.ui_licence_inventory_unavailable_this_a_347);}
        }else if(titleId==R.string.privacy_title)content=Words.text(R.string.privacy_text);
        else content=productVersion()+"\n\n"+Words.text(R.string.about_project);
        TextView text=label(content,16,light,false);text.setTextIsSelectable(false);
        reader.addView(text,new ScrollView.LayoutParams(-1,-2));
        reader.setOnKeyListener((v,k,e)->{
            if(k!=19&&k!=20&&k!=92&&k!=93)return false;
            if(e.getAction()==KeyEvent.ACTION_DOWN)reader.scrollBy(0,(k==19||k==92?-1:1)*u(k>=92?280:48));
            return true;
        });
        footer.addView(hint(Key.BACK,Words.text(R.string.ui_back_31)));reader.requestFocus();
    }
    private Runnable removeSystemBack;
    @androidx.annotation.RequiresApi(33)
    private static final class SystemBack {
        static Runnable attach(MainActivity host){
            android.window.OnBackInvokedDispatcher dispatcher=host.getOnBackInvokedDispatcher();
            android.window.OnBackInvokedCallback callback=host::navigateBack;
            dispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);
            return ()->dispatcher.unregisterOnBackInvokedCallback(callback);
        }
    }
    @Override public void onBackPressed(){navigateBack();}
    private void navigateBack(){
        if(isFinishing()||isDestroyed())return;
        interactWithPanel();
        if(smartPopup!=null){closeSmartPopup();return;}
        switch(page){
            case "audioSync":clear();return;
            case "audio":closeAudio(true);return;
            case "zLoading":case "zFailed":case "zPlayer":returnFromNative();return;
            case "phone":phoneBack.run();return;
            case "firstMethod":firstLanguage();return;
            case "saving":return;
            case "digits":if(useNativePlayer)channels();else clear();return;
            case "groups":drawList();return;
            case "movieDetail":case "transport":fadeOut();return;
            case "record":previous.run();return;
            case "aboutText":section=8;submenu(0);return;
            case "sub":settings(section);return;
            case "info":case "detail":case "channels":case "grid":
                if(page.equals("grid")){
                    if(gridTool!=GuideBar.GRID){gridTool=GuideBar.GRID;drawGrid();return;}
                    stopRows();gridCache.clear();
                    if(!useNativePlayer&&(exo!=null||vlc!=null||loading())){clear();return;}
                }
                if(exo==null&&vlc==null&&!loading())backToVideo();else fadeOut();return;
            case "schedule":scheduleReturn.run();return;
            case "archive":if(archiveReading)toggleArchiveReading();else archiveReturn.run();return;
            case "tools":case "alarms":case "gridDrop":case "fetch":case "edit":case "confirm":case "event":case "errorNotice":previous.run();return;
            case "picture":if(movie!=null)leaveMovie();else{section=1;submenu(1);}return;
            case "sleep":case "settings":case "programMenu":menu();return;
            case "menu":backToVideo();return;
            case "options":if(server!=null&&saved==server.cfg){section=0;submenu(1);}else setup("");return;
            case "startProblem":stopStartup();finish();return;
            case "loading":case "forget":setup("");return;
            case "setup":if(server!=null){saved=server.cfg;refreshData();section=0;submenu(0);return;}else{firstMethod();return;}
            case "failed":if(movie!=null)leaveMovie();else channels();return;
            case "live":if(movie!=null){leaveMovie();return;}break;
        }
        finish();
    }
    void select(){
        if(movie!=null){movieOK();return;}
        switch(page){
            case "live":info();break;
            case "info":info(true);break;
            case "detail":
                if(replaySelected&&canReplay())startOffer();else fadeOut();
                break;
            case "digits":finishDial();break;
            case "channels":tune(nav.commit());break;
            case "groups":nav.browse(nav.picker,channel);drawList();break;
            case "grid":if(gridTool!=GuideBar.GRID)openGridTool();else event(gridSelected(),this::drawGrid);break;
            case "archive":
                if(archiveReading)toggleArchiveReading();
                else if(!recordings.isEmpty())event(recordings.get(archiveIndex),this::drawArchive);
                break;
            case "schedule":if(!scheduleList.isEmpty())event(scheduleList.get(epgIndex),this::drawSchedule);break;
        }
    }
    void arrow(int key,int repeats){
        int dx=key==21?-1:key==22?1:0,dy=key==19?-1:key==20?1:0;
        if(movie!=null){movieArrow(dx,dy,repeats);return;}
        switch(page){
            case "live":case "info":
                if(dy!=0)tune(nav.zap(channel,-dy,flag("cross")),repeats>0);
                else if(dx<0)menu();else grid();
                break;
            case "detail":
                if(dx!=0){selectReplay(false);browseDetail(dx);}
                else if(replaySelected){if(dy<0 || !canReplay())selectReplay(false);}
                else if(Overlay.focusReplay(canReplay(),reading!=null&&reading.canScrollVertically(1),dy))selectReplay(true);
                else readBy(dy,false);
                break;
            case "channels":
                if(dy!=0){moveInList(dy);return;}
                else if(!flag("side"))nav.browse(nav.pick(nav.view,dx),channel);
                else if(dx<0){if(nav.groups.size()>1){nav.picker=nav.view;showLists(true);}return;}
                else{fadeOut();return;}
                drawList();break;
            case "groups":
                if(dx>0){drawList();return;}
                nav.picker=nav.pick(nav.picker,dy);showLists(true);break;
            case "grid":
                gridMove(dx,dy);break;
            case "schedule":
                if(dx!=0){
                    java.util.List<Integer> ids=nav.list().ids;
                    openSchedule(ids.get(Math.floorMod(nav.list().position(scheduleChannel)+dx,ids.size())),scheduleReturn);
                }else if(!scheduleList.isEmpty()){epgIndex=Math.floorMod(epgIndex+dy,scheduleList.size());drawSchedule();}
                break;
            case "archive":moveArchive(dx,dy);break;
        }
    }
    private String backKeyPage;
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getKeyCode()!=KeyEvent.KEYCODE_BACK&&e.getKeyCode()!=KeyEvent.KEYCODE_ESCAPE)interactWithPanel();
        // KeyEvent times are uptime, the stream timer uses elapsed real time.
        long savedTime=inputAt;
        inputAt=SystemClock.elapsedRealtime()-Math.max(0,SystemClock.uptimeMillis()-
            (e.getRepeatCount()==0?e.getDownTime():e.getEventTime()));
        try{return handleInput(e);}finally{inputAt=savedTime;}
    }
    private boolean handleInput(KeyEvent e){
        int k=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN,ok=k==23||k==66||k==160;
        if(zidooDevice&&(k==KeyEvent.KEYCODE_PROG_RED||k==KeyEvent.KEYCODE_PROG_GREEN||
                k==KeyEvent.KEYCODE_PROG_YELLOW||k==KeyEvent.KEYCODE_PROG_BLUE))return super.dispatchKeyEvent(e);
        if(down&&reading!=null)restartAutoRead();
        if(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_ESCAPE){
            if(down){if(e.getRepeatCount()==0)backKeyPage=page;}
            else if(e.getAction()==KeyEvent.ACTION_UP){
                String owner=backKeyPage;backKeyPage=null;
                if(owner!=null&&owner.equals(page)&&!e.isCanceled()){
                    cancelLeft();ui.removeCallbacks(longPress);holdKey=0;held=false;
                    navigateBack();
                }
            }
            return true;
        }
        if(handleSmartActionKey(e))return true;
        if(page.equals("audioSync")){
            if(k==KeyEvent.KEYCODE_DPAD_UP){
                if(down&&e.getRepeatCount()==0)previewSync(2);
                return true;
            }
            if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_DOWN){
                if(down)previewSync(k==KeyEvent.KEYCODE_DPAD_LEFT?-1:k==KeyEvent.KEYCODE_DPAD_RIGHT?1:0);
                return true;
            }
            if(ok||k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_ESCAPE){
                if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled()){
                    if(ok)saveSync();else clear();
                }
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if(k==KeyEvent.KEYCODE_PROG_YELLOW||k==KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK){
            if(active&&server!=null&&smartPopup==null&&(video()||inTransport()||page.equals("audio"))){
                if(down&&e.getRepeatCount()==0){
                    cancelLeft();
                    if(page.equals("audio"))closeAudio(true);else audioMenu();
                }
                return true;
            }
        }
        if(k==KeyEvent.KEYCODE_DPAD_LEFT&&(leftPress.pending()||(down&&audioLeftContext()&&smartPopup==null))){
            if(down&&e.getRepeatCount()==0){
                cancelLeft();leftPress.down(e.getDownTime(),epoch);
                ui.postAtTime(heldLeft,e.getDownTime()+LeftPress.HOLD_MS);
            }else if(!down){
                ui.removeCallbacks(heldLeft);
                finishLeft(e.getEventTime(),true,!e.isCanceled()&&e.getAction()==KeyEvent.ACTION_UP);
            }
            return true;
        }
        if(down&&leftPress.pending())cancelLeft();
        if(page.equals("audio")&&(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_ESCAPE)){
            if(down&&e.getRepeatCount()==0)closeAudio(true);
            return true;
        }
        if(k==KeyEvent.KEYCODE_DPAD_DOWN&&(togglePressPage!=null||(n("toggleRemote",0)==1&&toggleContext()))){
            if(down){if(e.getRepeatCount()==0){togglePressPage=page;toggleHeld=false;ui.postDelayed(toggleLong,500);}}
            else{ui.removeCallbacks(toggleLong);String old=togglePressPage;togglePressPage=null;if(!toggleHeld&&!e.isCanceled()&&toggleContext()&&page.equals(old))arrow(k,0);toggleHeld=false;}
            return true;
        }
        if(k==KeyEvent.KEYCODE_DPAD_RIGHT && (rightPage!=null || (playKey()==2&&active&&server!=null&&(video()||inTransport()||(page.equals("archive")&&tab==0))))){
            if(down){if(e.getRepeatCount()==0){rightPage=page;rightHeld=false;ui.postDelayed(rightLong,650);}}
            else {ui.removeCallbacks(rightLong);String old=rightPage;rightPage=null;if(!rightHeld&&!e.isCanceled()&&page.equals(old))arrow(k,0);}
            return true;
        }
        if(!down&&(k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN)&&directionHeld&&deferredTune!=null){
            // The final key-up can flush the ticket immediately. Keep the
            // native release guard for a held LibVLC switch on Mi TV.
            if(!miTv||engine==0)openAfter=miTv?SystemClock.elapsedRealtime()+80:0;
            ui.removeCallbacks(deferredTune);deferredTune.run();return true;
        }
        if(ok&&holdKey==k){
            if(!down){
                ui.removeCallbacks(longPress);holdKey=0;
                if(!held&&!e.isCanceled()&&page.equals(pressPage))select();else if(e.isCanceled()&&!held){if(page.equals("digits")){if(useNativePlayer)channels();else clear();}else hide.run();}
                held=false;
            }
            return true;
        }
        if(cycleMenu(k,down))return true;
        if(!active||server==null)return super.dispatchKeyEvent(e);
        if(useNativePlayer&&page.equals("channels")&&Dial.digit(k)>=0){
            if(down&&e.getRepeatCount()==0)digitInput(Dial.digit(k));
            return true;
        }
        if(page.equals("settings") && k>=19 && k<=22){
            if(down){
                if(k==19||k==20)settings(Math.floorMod(section+(k==19?-1:1),sections.length));
                else if(k==22)submenu(0);
                else menu();
            }
            return true;
        }
        if(down&&(inTransport()||page.equals("info")||page.equals("detail"))&&k>=19&&k<=22){
            resumePanel();
        }
        if(page.equals("gridDrop")&&k==KeyEvent.KEYCODE_MENU){
            if(down&&e.getRepeatCount()==0)drawGrid();
            return true;
        }
        if(page.equals("grid")&&k==KeyEvent.KEYCODE_MENU){
            if(down&&e.getRepeatCount()==0){
                gridTool=gridTool==GuideBar.GRID?GuideBar.BOUQUET:GuideBar.GRID;
                drawGrid();
            }
            return true;
        }
        if(page.equals("menu") && k==21){
            if(down)backToVideo();
            return true;
        }
        if(page.equals("record")&&reading!=null&&(k==19||k==20||k==92||k==93)){
            if(down)readBy(k==19||k==92?-1:1,k>=92);
            return true;
        }
        // Event actions retain focus; vertical keys always control the description.
        if(page.equals("event")&&reading!=null){
            if(k==19||k==20||k==92||k==93){
                if(down){manualRead=true;ui.removeCallbacks(autoRead);
                    if(e.getRepeatCount()==0)readBy(k==19||k==92?-1:1,k>=92);
                    else reading.scrollBy(0,u(k==19||k==92?-24:24));
                }return true;
            }
            if(k==21||k==22){
                if(down&&!eventActions.isEmpty()){
                    int at=eventActions.indexOf(getCurrentFocus());
                    eventActions.get(Math.max(0,Math.min(eventActions.size()-1,at+(k==21?-1:1)))).requestFocus();
                }return true;
            }
        }
        if(!video()&&!page.equals("digits")&&!page.equals("channels")&&!page.equals("groups")&&
           !page.equals("grid")&&!page.equals("schedule")&&!page.equals("archive")&&!inTransport())
            return super.dispatchKeyEvent(e);
        if(ok&&down){
            if(e.getRepeatCount()==0){
                holdKey=k;held=false;pressPage=page;ui.removeCallbacks(hide);ui.removeCallbacks(dialFinish);
                resumePanel();
                if(movie==null&&(video()||page.equals("channels")||page.equals("grid")||page.equals("archive")))ui.postDelayed(longPress,550);
            }
            return true;
        }
        if(!down)return super.dispatchKeyEvent(e);
        if(movie!=null){
            if(k==85||k==126||k==127||k==KeyEvent.KEYCODE_PROG_RED){if(e.getRepeatCount()==0){if(k==85||k==KeyEvent.KEYCODE_PROG_RED)togglePause();else setPlaying(k==126);}return true;}
            if(k==86){leaveMovie();return true;}
            if(k==89||k==90){skipMovie(k==89?-1:1,e.getRepeatCount());return true;}
        }else{
            if(page.equals("archive")&&tab==0&&!recordings.isEmpty()&&
               (k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||k==KeyEvent.KEYCODE_PROG_RED)){
                if(e.getRepeatCount()==0){Show item=recordings.get(archiveIndex);playRecording(item,resume(item));}
                return true;
            }
            if((k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||k==KeyEvent.KEYCODE_PROG_RED)&&video()){
                if(e.getRepeatCount()!=0)return true;
                requestReplay();
                return true;
            }
            int d=Dial.digit(k);
            if(d==0&&digits.isEmpty()&&toggleContext()&&n("toggleZero",0)==0){if(e.getRepeatCount()==0)toggleChannel();return true;}
            if(d>=0&&(video()||page.equals("channels")||page.equals("groups")||page.equals("digits"))){
                if(e.getRepeatCount()==0)digitInput(d);return true;
            }
            if(page.equals("digits")&&(k==56||k==158||k==67)){digitInput(k==67?-3:-2);return true;}
            if(k==82){menu();return true;}
            if(k==172){grid();return true;}
            if(k==166||k==167){if(e.getRepeatCount()==0)tune(nav.zap(channel,k==166?1:-1,flag("cross")),false);return true;}
        }
        if(k>=19&&k<=22){
            long time=SystemClock.elapsedRealtime();
            if(e.getRepeatCount()==0||time-lastKey>=(video()?300:105)){lastKey=time;arrow(k,e.getRepeatCount());}
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
