package de.tvprobe;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.widget.TextView;

/** No TV credentials, networking or player until the user storage is available. */
public final class EarlyStart extends Activity {
    private boolean listening,handedOff;
    private final BroadcastReceiver unlock=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_USER_UNLOCKED.equals(i.getAction()))advance();
        }
    };
    private void advance(){
        if(handedOff||isFinishing())return;
        if(BootReceiver.mainSeen){finish();return;}
        if(!BootReceiver.unlocked(this))return;
        handedOff=true;
        BootReceiver.mark("Benutzerspeicher bereit");
        BootReceiver.startMain(this,false);
        finish();
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        if(BootReceiver.mainSeen||BootReceiver.unlocked(this)){advance();return;}
        TextView logo=new TextView(this);
        logo.setText(R.string.app_name);logo.setTextSize(38);logo.setTextColor(0xfffafafa);
        logo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        logo.setGravity(android.view.Gravity.CENTER);
        logo.setBackgroundColor(0xff11151b);setContentView(logo);
        IntentFilter filter=new IntentFilter(Intent.ACTION_USER_UNLOCKED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(unlock,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unlock,filter);
        listening=true;
        advance();
    }
    @Override protected void onResume(){super.onResume();advance();}
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus){BootReceiver.mark("Startfenster im Vordergrund");advance();}
    }
    @Override protected void onDestroy(){
        if(listening)unregisterReceiver(unlock);
        super.onDestroy();
    }
}
