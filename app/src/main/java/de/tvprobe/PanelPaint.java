package de.tvprobe;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Same silhouette for the fill and shadow. Stroke is entirely inside the bounds. */
final class PanelPaint extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    private final float radius;
    private final int[] tones;
    private final RectF area=new RectF(),rim=new RectF();
    private Paint edge;
    private float curve;
    PanelPaint(float r,int... colors){radius=r;tones=colors;if(colors.length==1)paint.setColor(colors[0]);}
    PanelPaint border(float width,int color){
        edge=new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setColor(color);edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(width);
        return this;
    }
    static PanelPaint panel(boolean day,int opacity,float radius){
        int a=opacity<<24;
        return day?new PanelPaint(radius,a|0x00f9fcff,a|0x00edf4fc,a|0x00e3edf8):
            new PanelPaint(radius,a|0x001b3048,a|0x00122235,a|0x000b1524);
    }
    @Override protected void onBoundsChange(Rect b){
        area.set(b);
        curve=Math.min(radius,Math.min(b.width(),b.height())*.5f);
        if(edge!=null){
            float d=edge.getStrokeWidth()*.5f;
            rim.set(area);rim.inset(d,d);
        }
        if(tones.length>1&&!b.isEmpty())paint.setShader(new LinearGradient(b.left,b.top,b.left+b.width()*.055f,b.bottom,
            tones,null,Shader.TileMode.CLAMP));
    }
    @Override public void draw(Canvas c){
        if(area.isEmpty())return;
        c.drawRoundRect(area,curve,curve,paint);
        if(edge!=null&&!rim.isEmpty()){
            float r=Math.max(0,curve-edge.getStrokeWidth()*.5f);
            c.drawRoundRect(rim,r,r,edge);
        }
    }
    @Override public void getOutline(Outline o){
        if(!getBounds().isEmpty()){o.setRoundRect(getBounds(),curve);o.setAlpha(paint.getAlpha()/255f);}
    }
    @Override public void setAlpha(int a){paint.setAlpha(a);if(edge!=null)edge.setAlpha(a);invalidateSelf();}
    @Override public int getAlpha(){return paint.getAlpha();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);if(edge!=null)edge.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
