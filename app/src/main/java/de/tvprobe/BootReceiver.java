package de.tvprobe;

import android.content.*;
import android.os.SystemClock;
import android.os.UserManager;

public final class BootReceiver extends BroadcastReceiver {
    static boolean mainSeen, earlyRequested;
    static long lastAttempt=-1;
    static void mark(String phase){
        android.util.Log.i("JusTVH","START43 "+SystemClock.elapsedRealtime()+" ms "+phase);
    }
    static boolean permitted(Context context) {
        return android.os.Build.VERSION.SDK_INT < 29 || android.provider.Settings.canDrawOverlays(context);
    }
    static boolean unlocked(Context context){
        UserManager users=context.getSystemService(UserManager.class);
        return users!=null && users.isUserUnlocked();
    }
    private static SharedPreferences early(Context c){
        return c.createDeviceProtectedStorageContext().getSharedPreferences("boot_only",Context.MODE_PRIVATE);
    }
    static void sync(Context c){
        // Only mirror the opt-in flag. All TVH data stays in credential-protected storage.
        try{
            boolean enabled=c.getSharedPreferences("private",Context.MODE_PRIVATE).getInt("bootStart",0)==1;
            if(early(c).getBoolean("enabled",false)!=enabled)early(c).edit().putBoolean("enabled",enabled).apply();
        }catch(RuntimeException e){mark("Fruehstart-Option nicht verfuegbar");}
    }
    static void startMain(Context context,boolean fallback){
        if(mainSeen||!unlocked(context))return;
        if(context.getSharedPreferences("private", Context.MODE_PRIVATE).getInt("bootStart",0)!=1){
            mark("Interner Autostart aus");return;
        }
        if(!permitted(context)){mark("Autostart-Berechtigung fehlt");return;}
        long now=SystemClock.elapsedRealtime();
        if(!Startup.requestBoot(mainSeen,lastAttempt,now,fallback))return;
        lastAttempt=now;
        try{
            context.startActivity(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("justvh_boot",true));
            mark("App angefordert");
        }catch(RuntimeException e){lastAttempt=-1;mark("Start abgelehnt");}
    }
    @Override public void onReceive(Context context,Intent intent){
        String action=intent.getAction();
        boolean locked=Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action);
        if(!locked&&!Intent.ACTION_BOOT_COMPLETED.equals(action))return;
        mark(locked?"LOCKED_BOOT_COMPLETED":"BOOT_COMPLETED");
        if(mainSeen)return;
        if(unlocked(context)){
            if(!locked&&lastAttempt>=0&&SystemClock.elapsedRealtime()-lastAttempt<1500){
                // An early launch may have been silently denied. Give a pending
                // Activity time to acknowledge it before retrying on normal boot.
                final PendingResult result=goAsync();
                final Context app=context.getApplicationContext();
                long remaining=Math.max(1L,1500L-(SystemClock.elapsedRealtime()-lastAttempt));
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                    try{startMain(app,true);}finally{result.finish();}
                },remaining);
            }else startMain(context,!locked);
            return;
        }
        if(!locked||earlyRequested)return;
        try{
            if(!early(context).getBoolean("enabled",false)||!permitted(context))return;
            context.startActivity(new Intent(context,EarlyStart.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            earlyRequested=true;mark("Startfenster angefordert");
        }catch(RuntimeException e){mark("Warte auf normalen Systemstart");}
    }
}
