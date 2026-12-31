package de.tvprobe;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Monochrome 24-unit symbols, tinted with the current row label. */
final class MenuIcon extends Drawable {
    enum Kind { TV, GUIDE, RECORDINGS, SETTINGS, NETWORK, PLAYER, SCREEN, CHANNELS, MEDIA, TIMER, SEARCH, DROP, INFO, NEXT, AUDIO, REMOTE, HOME, SLEEP, SYNC, SIGNAL }
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Kind kind;

    MenuIcon(Kind kind, int size, int color) {
        this.kind = kind;
        setBounds(0,0,size,size);
        p.setColor(color);
        p.setStrokeWidth(1.65f);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    private static final Path TRIANGLE=new Path(),MOON=new Path();
    static {
        TRIANGLE.moveTo(9,7);
        TRIANGLE.lineTo(17,12);
        TRIANGLE.lineTo(9,17);
        TRIANGLE.close();
        MOON.moveTo(20.8f,15);
        MOON.cubicTo(12,18,6,10,10,3);
        MOON.cubicTo(-1,5,1,21,12,21);
        MOON.quadTo(18,21,20.8f,15);
    }

    @Override public void draw(Canvas c) {
        Rect bounds = getBounds();
        c.save();
        c.translate(bounds.left,bounds.top);
        c.scale(bounds.width()/24f,bounds.height()/24f);
        p.setStyle(Paint.Style.STROKE);
        switch (kind) {
            case NEXT:
                c.drawLine(9,5,16,12,p);c.drawLine(16,12,9,19,p);
                break;
            case SIGNAL:
                p.setStrokeWidth(2.6f);
                c.drawLine(4,10,4,14,p);c.drawLine(9,5,9,19,p);
                c.drawLine(14,8,14,16,p);c.drawLine(19,3,19,21,p);
                break;
            case AUDIO:
                c.drawLine(3,9,7,9,p);c.drawLine(7,9,12,5,p);
                c.drawLine(12,5,12,19,p);c.drawLine(12,19,7,15,p);
                c.drawLine(7,15,3,15,p);c.drawLine(3,15,3,9,p);
                c.drawArc(9,7,17,17,-52,104,false,p);
                c.drawArc(6,3,21,21,-48,96,false,p);
                break;
            case SYNC:
                c.drawArc(3,3,21,21,-125,268,false,p);
                c.drawLine(2,4,2,10,p);c.drawLine(2,10,7,10,p);
                c.drawLine(12,7,12,12,p);c.drawLine(12,12,16,14,p);
                break;
            case REMOTE:
                c.drawRoundRect(6,2,18,22,4,4,p);
                c.drawCircle(12,9,3,p);
                c.drawLine(10,15,14,15,p);c.drawLine(10,18,14,18,p);
                break;
            case HOME:
                c.drawLine(2,11,12,3,p);c.drawLine(12,3,22,11,p);
                c.drawLine(5,9,5,21,p);c.drawLine(19,9,19,21,p);
                c.drawLine(5,21,19,21,p);c.drawCircle(12,14,2,p);
                break;
            case SLEEP:
                c.drawPath(MOON,p);
                break;
            case INFO:
                c.drawCircle(12,12,9.7f,p);
                c.drawLine(12,11,12,17,p);
                c.drawLine(10.6f,11,12,11,p);
                c.drawLine(10.4f,17,13.6f,17,p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12,7.3f,1.15f,p);
                break;
            case SEARCH:
                c.drawCircle(10,10,6.6f,p);
                c.drawLine(15,15,21,21,p);
                break;
            case DROP:
                c.drawLine(5,9,12,16,p);
                c.drawLine(12,16,19,9,p);
                break;
            case TV:
                c.drawRoundRect(2,6,22,21,3,3,p);
                c.drawLine(8,2,12,6,p);
                c.drawLine(16,2,12,6,p);
                break;
            case GUIDE:
                c.drawRoundRect(2,4,22,21,2,2,p);
                c.drawLine(2,9,22,9,p);
                c.drawLine(7,2,7,6,p);
                c.drawLine(17,2,17,6,p);
                c.drawLine(6,13,13,13,p);
                c.drawLine(6,17,17,17,p);
                break;
            case RECORDINGS:
                c.drawRoundRect(2,4,22,20,3,3,p);
                c.drawCircle(12,12,4,p);
                break;
            case SETTINGS:
                for (int i=0;i<3;i++) {
                    int y=5+7*i, x=i==1 ? 16 : 8;
                    c.drawLine(2,y,x-2.5f,y,p);
                    c.drawCircle(x,y,2.5f,p);
                    c.drawLine(x+2.5f,y,22,y,p);
                }
                break;
            case NETWORK:
                for (int y=3;y<=15;y+=6) {
                    c.drawRoundRect(3,y,21,y+5,1.4f,1.4f,p);
                    c.drawPoint(6,y+2.5f,p);
                }
                break;
            case PLAYER:
                c.drawCircle(12,12,10,p);
                c.drawPath(TRIANGLE,p);
                break;
            case SCREEN:
                c.drawRoundRect(2,3,22,17,2,2,p);
                c.drawLine(12,17,12,21,p);
                c.drawLine(7,21,17,21,p);
                break;
            case CHANNELS:
                for(int y=5;y<=19;y+=7) {
                    c.drawCircle(4,y,1.5f,p);
                    c.drawLine(9,y,21,y,p);
                }
                break;
            case MEDIA:
                c.drawRoundRect(2,4,22,20,2,2,p);
                c.drawPath(TRIANGLE,p);
                break;
            case TIMER:
                c.drawCircle(12,12,9.5f,p);
                c.drawLine(12,6,12,12,p);
                c.drawLine(12,12,16,14,p);
                break;
        }
        c.restore();
    }
    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { p.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
