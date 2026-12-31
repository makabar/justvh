package de.tvprobe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** A single unscrolled surface for both the time and its background. */
// Created in code only. The activity owns the user-selected clock format, scale and panel theme.
@android.annotation.SuppressLint("ViewConstructor")
final class ClockBadge extends View {
    private final MainActivity host;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final PanelPaint plate;
    private String value="";
    private float baseline;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            long now=System.currentTimeMillis();
            value=host.tm(now/1000);
            setContentDescription(value+Words.text(R.string.ui__23));
            invalidate();
            postDelayed(this,60000-now%60000+25);
        }
    };

    ClockBadge(MainActivity host){
        super(host);
        this.host=host;
        text.setColor(host.light);
        text.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        text.setTextAlign(Paint.Align.CENTER);
        plate=host.badgeSurface();
        setFocusable(false);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        removeCallbacks(tick);
        tick.run();
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        plate.setBounds(1,1,w-1,h-1);
        text.setTextSize(host.u(17));
        Paint.FontMetrics f=text.getFontMetrics();
        float fit=Math.min((h-4f)/(f.bottom-f.top),(w-8f)/text.measureText("88:88"));
        if(fit<1)text.setTextSize(text.getTextSize()*Math.max(.1f,fit));
        f=text.getFontMetrics();
        baseline=(h-f.top-f.bottom)/2f;
    }
    @Override protected void onDraw(Canvas canvas){
        plate.draw(canvas);
        canvas.drawText(value,getWidth()*.5f,baseline,text);
    }
}
