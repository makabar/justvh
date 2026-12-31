package de.tvprobe;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.PathInterpolator;
import java.util.ArrayList;

/** Only the visible range (plus the incoming row) is measured and painted. */
// Created in code only. The current station group or recording list and its active selection are required.
@android.annotation.SuppressLint("ViewConstructor")
final class StationList extends View {
    private final MainActivity host;
    private final boolean day,side;
    private final int count;
    private final Nav.Group group;
    private final java.util.List<Show> archive;
    private final int archiveTab;
    private final TextPaint name=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final TextPaint program=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final TextPaint number=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    private final PanelPaint focus,playing;
    private final PathInterpolator smooth=new PathInterpolator(.20f,.75f,.28f,1f);
    private final ArrayList<Row> rows=new ArrayList<>();
    private boolean focused;
    private float offset,cursor;
    private ValueAnimator animation;
    private int chosen;
    private float scale,logoX,nameX,programX,end;
    private float u(float n){return scale*n;}

    StationList(MainActivity a,boolean isSide,boolean hasFocus){
        this(a,isSide,hasFocus,null);
    }
    StationList(MainActivity a,boolean isSide,boolean hasFocus,java.util.List<Show> data){
        super(a);host=a;day=a.day;side=isSide;focused=hasFocus;
        archive=data;archiveTab=a.tab;group=data==null?a.nav.list():null;
        scale=a.u(100)/100f;
        count=a.flag("denseRows")?12:10;
        focus=host.rowPaint(RowTone.FOCUS);playing=host.rowPaint(RowTone.ACTIVE);
        name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        name.setTextSize(u(count==10?18.5f:17));
        program.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        program.setTextSize(u(count==10?18:16));
        number.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        number.setTextAlign(Paint.Align.RIGHT);
        number.setTextSize(u(count==10?16:15));
        number.setFontFeatureSettings("'tnum' 1");
        if(archive!=null){
            name.setTextSize(u(count==10?16:15));
            program.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        }
        chosen=selectedIndex();
        cursor=chosen;offset=Nav.startRow(chosen,total(),count);
        describe();
    }
    private int total(){return archive==null?group.ids.size():archive.size();}
    private int selectedIndex(){return archive==null?group.position(host.nav.focus):host.archiveIndex;}
    private void describe(){
        setContentDescription(archive==null?group.title+", "+host.stationLabel(host.nav.focus):
            archive.get(chosen).title+", "+(chosen+1)+Words.text(R.string.ui_of_392)+total());
    }
    private final class Row {
        final int index;
        final boolean live;
        final String label,title,num,mark;
        final Logos.Slot logo;
        Row(int i){
            index=i;
            if(archive!=null){
                Show item=archive.get(i);
                Integer ch=host.server.index.get(item.channel);
                long at=archiveTab==0?item.real:item.start;
                live=item.recording();
                mark=live?"●":archiveTab==1?"◷":host.resume(item)>0?"▶":"";
                num="";
                label=fit(host.date(at)+"  "+host.tm(at),name,programX-nameX-u(8));
                title=fit(host.title(item),program,end-u(mark.isEmpty()?12:34)-programX);
                logo=ch==null?new Logos.Slot(StationList.this,item.name,0):host.logoSlot(StationList.this,ch,item);
                return;
            }
            int id=group.ids.get(i);live=id==host.channel;
            Server.Station station=host.server.stations.get(id);
            Show s=host.current(id);
            mark=host.mark(s);
            String n=station.number.display(host.numberMode,id);
            num=fit(n,number,logoX-u(14));
            label=fit(station.name,name,programX-nameX-u(12));
            float spare=mark.isEmpty()?0:u(21);
            title=fit(host.title(s),program,end-u(13)-spare-programX);
            logo=host.logoSlot(StationList.this,id,s);
        }
        void draw(Canvas c,float cy,float h){
            int fg=host.light;
            int sub=host.muted;
            number.setColor(sub);name.setColor(archive==null?fg:sub);program.setColor(archive==null?sub:fg);
            if(!num.isEmpty())c.drawText(num,logoX-u(9),baseline(number,cy),number);
            float iconH=Overlay.piconHeight(scale,h);
            logo.draw(c,logoX,cy-iconH/2,Overlay.piconWidth(scale),iconH,LogoTone.surface(day,false,false),fg);
            c.drawText(label,nameX,baseline(name,cy),name);
            c.drawText(title,programX,baseline(program,cy),program);
            float x=end-u(17);
            if(!mark.isEmpty()){
                if(mark.equals("●")){
                    fill.setColor(0xfffc4048);c.drawCircle(x,cy,u(4.5f),fill);
                }else if(mark.equals("▶")){
                    c.drawText(mark,x-u(6),baseline(name,cy),name);
                }else{
                    fill.setColor(sub);fill.setStyle(Paint.Style.STROKE);fill.setStrokeWidth(u(1.35f));
                    c.drawCircle(x,cy,u(6),fill);c.drawLine(x,cy,x,cy-u(4),fill);
                    c.drawLine(x,cy,x+u(3),cy+u(1.7f),fill);fill.setStyle(Paint.Style.FILL);
                }
            }
        }
    }
    private static String fit(String t,TextPaint paint,float width){
        return width<=0?"":TextUtils.ellipsize(t,paint,width,TextUtils.TruncateAt.END).toString();
    }
    private static float baseline(Paint p,float cy){return cy-(p.ascent()+p.descent())*.5f;}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        end=w-u(total()>count?25:3);
        logoX=archive!=null||host.numberMode==2?u(10):u(57);
        nameX=logoX+u(63);
        programX=nameX+u(archive!=null?145:side?151:165);
        int height=Math.round(h/(float)count-u(4));
        focus.setBounds(Math.round(u(2)),0,Math.round(end),height);
        playing.setBounds(focus.getBounds());
        rows.clear();prepare((int)offset,(int)offset);
    }
    private void prepare(int first,int last){
        int from=Math.max(0,first),to=Math.min(total(),last+count);
        rows.removeIf(r->r.index<from||r.index>=to);
        for(int i=from;i<to;i++){
            boolean exists=false;
            for(Row r:rows)if(r.index==i){exists=true;break;}
            if(!exists)rows.add(new Row(i));
        }
    }
    void move(){
        int next=selectedIndex();
        int start=Nav.startRow(next,total(),count);
        if(animation!=null)animation.cancel();
        boolean animate=!host.flag("still")&&getWidth()>0&&Math.abs(next-chosen)==1&&Math.abs(start-offset)<2;
        chosen=next;
        describe();
        if(!animate){
            offset=start;cursor=next;
            if(getWidth()>0)prepare(start,start);
            invalidate();return;
        }
        float oldOffset=offset,oldCursor=cursor;
        prepare((int)Math.min(start,offset),(int)Math.ceil(Math.max(start,offset)));
        animation=ValueAnimator.ofFloat(0,1);
        animation.setDuration(155);animation.setInterpolator(smooth);
        animation.addUpdateListener(v->{
            float k=v.getAnimatedFraction();
            offset=oldOffset+(start-oldOffset)*k;
            cursor=oldCursor+(next-oldCursor)*k;
            invalidate();
        });
        animation.start();
    }
    @Override protected void onDetachedFromWindow(){
        if(animation!=null)animation.cancel();
        super.onDetachedFromWindow();
    }
    private void plate(Canvas c,PanelPaint background,float top){
        c.save();c.translate(0,top);background.draw(c);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        float h=getHeight()/(float)count,top=(cursor-offset)*h+u(2);
        for(int i=0;i<rows.size();i++){
            Row r=rows.get(i);
            if(r.live)plate(c,playing,(r.index-offset)*h+u(2));
        }
        if(focused)plate(c,focus,top);
        for(int i=0;i<rows.size();i++){
            Row r=rows.get(i);
            float cy=(r.index-offset+.5f)*h;
            if(cy>-h/2&&cy<getHeight()+h/2)r.draw(c,cy,h);
        }
        int size=total();
        if(size>count){
            RemoteHint.rail(c,fill,host,getWidth(),getHeight(),offset/(size-count),(float)count/size);
        }
    }
}
