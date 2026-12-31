package de.tvprobe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** Non-focusable key legend. The enclosing screen handles the remote. */
// Created in code only. The remote key and its localised action are supplied together at runtime.
@android.annotation.SuppressLint("ViewConstructor")
final class RemoteHint extends View {
    enum Key { OK, DETAILS, HOLD, UP, DOWN, LEFT, RIGHT, PLAY, RECORD, BACK, AUDIO }
    private final MainActivity host;
    private Key key;
    private String label;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final int size;
    private String fitted;
    private int fillColor;
    private boolean endArrow;
    private boolean pending;
    void searching(String name){
        if(pending&&label.equals(name))return;
        pending=true;label=name;
        setContentDescription(Words.text(R.string.ui_still_checking_availability_351));
        requestLayout();invalidate();
    }
    RemoteHint arrowAtEnd(){
        endArrow=key==Key.RIGHT;
        return this;
    }
    RemoteHint inHeader(){
        fillColor=host.day?0x1616416b:0x222e96ef;
        return this;
    }
    void refreshTone(){fillColor=host.badgeColor();invalidate();}
    void relabel(String name){
        if(name.equals(label))return;
        label=name;setContentDescription(keyName()+" "+name);
        requestLayout();invalidate();
    }
    void restart(String name,boolean confirm){
        Key next=confirm?Key.OK:Key.PLAY;
        if(!pending&&next==key&&name.equals(label))return;
        pending=false;
        label=name;key=next;
        setContentDescription(keyName()+" "+name);
        requestLayout();invalidate();
    }

    static int height(MainActivity host, int reference) {
        return Math.round(host.u(100) * reference * .009f);
    }

    RemoteHint(MainActivity host, Key key, String label) {
        this(host,key,label,host.u(Overlay.PILL));
    }

    RemoteHint(MainActivity host, Key key, String label, int pill) {
        super(host);
        fillColor=host.badgeColor();
        this.host = host;
        this.key = key;
        this.label = label;
        size = pill;
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(size * .51f);
        setContentDescription(keyName() + " " + (details() ? Words.text(R.string.ui_detailed_programme_info_381) : label));
    }

    private boolean details() { return key == Key.DETAILS; }
    private String keyName() {
        switch (key) {
            case BACK: return Words.text(R.string.ui_back_31);
            case HOLD: return Words.text(R.string.ui_hold_ok_382);
            case LEFT: return Words.text(R.string.ui_left_383);
            case RIGHT: return Words.text(R.string.ui_right_384);
            case UP: return Words.text(R.string.ui_up_414);
            case DOWN: return Words.text(R.string.ui_down_385);
            case PLAY: return host.playKey()==1?Words.text(R.string.ui_red_386):host.playKey()==2?Words.text(R.string.ui_hold_right_387):Words.text(R.string.ui_with_play_button_317);
            case AUDIO: return Words.text(host.zidooDevice?R.string.z9x_hold_left:R.string.sound_yellow);
            case RECORD: return Words.text(R.string.ui_recording_388);
            default: return "OK";
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        paint.setTextSize(size * .51f);
        int width = size;
        if (details()) width = Math.round(size * 3);
        else if (!label.isEmpty()) width += Math.round(size * .84f + paint.measureText(label));
        if ((key==Key.UP || key==Key.DOWN) && !label.isEmpty()) width=Math.max(width,host.u(128));
        int measured = resolveSize(Math.min(width, host.u(key==Key.LEFT || key==Key.RIGHT ? 310 : 245)), widthSpec);
        if(pending)paint.setTextSize(size*.48f);
        float available=measured-size*(pending?.5f:1.8f);
        fitted=TextUtils.ellipsize(label,paint,Math.max(0,available),TextUtils.TruncateAt.END).toString();
        setMeasuredDimension(measured, resolveSize(size, heightSpec));
    }

    private void text(Canvas c, String value, float x, float y, float size) {
        paint.setTextSize(size);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    @Override protected void onDraw(Canvas c) {
        float h = getHeight(), r = h / 2, w = getWidth();
        paint.setStyle(Paint.Style.FILL);
        if (w > h) {
            paint.setColor(isSelected() ? RowTone.color(host.day,RowTone.FOCUS) : fillColor);
            c.drawRoundRect(0, 0, w, h, r, r, paint);
            if(isSelected()){
                float d=Math.max(1,host.scaled(1.5f))/2;
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2*d);
                paint.setColor(RowTone.edge(host.day));
                c.drawRoundRect(d,d,w-d,h-d,r-d,r-d,paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        if(pending){
            paint.setColor(host.muted);
            text(c,fitted,w/2,r,h*.48f);
            return;
        }
        // The circle and capsule share a tangent and the same vertical bounds.
        disk(c, paint, Overlay.arrowCenter(w,h,endArrow), r, r, host.day, key);
        paint.setColor(host.light);
        if (key == Key.OK || key == Key.HOLD || details()) text(c, "OK", r, r, h * .42f);
        if ((key == Key.AUDIO && !host.zidooDevice) || (key == Key.PLAY && host.playKey()==1)) {
            // Both colour keys use the same inset dot on the standard grey disk.
            paint.setColor(key == Key.AUDIO ? 0xffffd633 : 0xfffc4048);
            c.drawCircle(r, r, r * .46f, paint);
            // Restore the standard label colour after drawing the coloured key.
            paint.setColor(host.light);
        } else if ((key == Key.PLAY && host.playKey()==2) || (key==Key.AUDIO&&host.zidooDevice)) {
            disk(c,paint,r,r,r,host.day,key==Key.AUDIO?Key.LEFT:Key.RIGHT);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(h*.045f);paint.setColor(host.light);c.drawArc(h*.08f,h*.08f,h*.92f,h*.92f,-90,250,false,paint);paint.setStyle(Paint.Style.FILL);
        } else if (key == Key.PLAY) {
            text(c, "▶", r*.81f, r, h*.35f);
            paint.setStrokeWidth(h*.047f);
            paint.setStrokeCap(Paint.Cap.BUTT);
            c.drawLine(h*.61f,h*.36f,h*.61f,h*.64f,paint);
            c.drawLine(h*.70f,h*.36f,h*.70f,h*.64f,paint);
        }
        if (key == Key.RECORD) {
            paint.setColor(0xfffc4048);
            c.drawCircle(r, r, r * .46f, paint);
            paint.setColor(host.light);
        }
        if (details()) {
            paint.setStrokeWidth(h * .066f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int i = -1; i <= 1; i++)
                c.drawLine(h * 1.3f, r + i * h * .17f, h * 1.9f, r + i * h * .17f, paint);
            c.drawLine(h * 2.13f, r + h * .07f, h * 2.31f, r - h * .11f, paint);
            c.drawLine(h * 2.31f, r - h * .11f, h * 2.49f, r + h * .07f, paint);
        } else if (!label.isEmpty()) text(c, fitted, Overlay.labelCenter(w,h,endArrow), r, h * .51f);
    }

    static void disk(Canvas c, Paint p, float x, float y, float r, boolean day, Key key) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(day ? 0xffbbd3ec : 0xff37536f);
        c.drawCircle(x,y,r,p);
        if (key == Key.HOLD) {
            float a = r * .84f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(r * .13f);
            p.setColor(day ? 0xff006b70 : 0xff82d7d2);
            c.drawArc(x-a, y-a, x+a, y+a, -90, 248, false, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (key == Key.BACK) {
            p.setColor(day ? 0xff17171a : 0xffffffff);
            p.setStrokeWidth(r*.13f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(x-r*.48f,y-r*.18f,x+r*.16f,y-r*.18f,p);
            c.drawLine(x-r*.48f,y-r*.18f,x-r*.20f,y-r*.46f,p);
            c.drawLine(x-r*.48f,y-r*.18f,x-r*.20f,y+r*.10f,p);
            p.setStyle(Paint.Style.STROKE);
            c.drawArc(x-r*.14f,y-r*.18f,x+r*.46f,y+r*.42f,-90,180,false,p);
            p.setStyle(Paint.Style.FILL);
            c.drawLine(x-r*.22f,y+r*.42f,x+r*.16f,y+r*.42f,p);
        }
        if (key != Key.UP && key != Key.DOWN && key != Key.LEFT && key != Key.RIGHT) return;
        c.save();
        c.translate(x,y);
        if (key == Key.DOWN) c.rotate(180);
        if (key == Key.LEFT) c.rotate(-90);
        if (key == Key.RIGHT) c.rotate(90);
        p.setColor(day ? 0xff17171a : 0xffffffff);
        p.setStrokeWidth(r * .13f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(0,r*.46f,0,-r*.46f,p);
        c.drawLine(-r*.37f,-r*.08f,0,-r*.46f,p);
        c.drawLine(r*.37f,-r*.08f,0,-r*.46f,p);
        c.restore();
    }

    static void rail(Canvas canvas, Paint p, MainActivity host, float right, float height,
                     float position, float fraction) {
        if (fraction >= 1 || height < host.u(60)) return;
        float r = height(host, 22) * .5f;
        float x = right - r;
        disk(canvas,p,x,r,r,host.day,Key.UP);
        disk(canvas,p,x,height-r,r,host.day,Key.DOWN);
        float start = r * 2.6f;
        float track = height - 2 * start;
        float half = host.u(4) * .5f;
        float thumb = Math.min(track,Math.max(host.u(18),fraction*track));
        float y = start + (track-thumb)*Math.max(0,Math.min(1,position));
        p.setColor(host.day ? 0x22000000 : 0x30ffffff);
        canvas.drawRoundRect(x-half,start,x+half,height-start,half,half,p);
        p.setColor(host.day ? 0xff326b9e : 0xff95caff);
        canvas.drawRoundRect(x-half,y,x+half,y+thumb,half,half,p);
    }

    // Created in code only. The rail takes its dimensions and palette from the active TV screen.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class Scroll extends android.widget.ScrollView {
        private final MainActivity host;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        Scroll(MainActivity host) {
            super(host);
            this.host = host;
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (getChildCount() == 0) return;
            int content = getChildAt(0).getHeight() + getPaddingTop() + getPaddingBottom();
            if (content <= getHeight()) return;
            canvas.save();
            canvas.translate(0,getScrollY());
            rail(canvas,brush,host,getWidth(),getHeight(),
                    (float)getScrollY()/(content-getHeight()), (float)getHeight()/content);
            canvas.restore();
        }
    }

    static View listRail(MainActivity host, int first, int count, int visible) {
        return new View(host) {
            final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                if (count > visible) rail(canvas,brush,host,getWidth(),getHeight(),
                        (float)first/(count-visible), (float)visible/count);
            }
        };
    }
}
