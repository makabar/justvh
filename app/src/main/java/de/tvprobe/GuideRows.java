package de.tvprobe;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Only the visible EPG rows. The header, clock and legends live outside this view. */
final class GuideRows {
    static final int COUNT=10;
    private final MainActivity host;
    private final LinearLayout table,details;
    private final int height,logoWidth,width,seconds;
    private final long origin;
    private final float piconWidth,piconHeight;
    private final ArrayList<Row> rows=new ArrayList<>(COUNT);
    private final TextView heading,description;
    private final android.widget.ScrollView reader;
    private Show preview;
    private final Runnable autoScroll=new Runnable(){
        @Override public void run(){
            if(!host.active||!host.page.equals("grid")||!reader.isAttachedToWindow()||!reader.isShown())return;
            if(reader.getHeight()==0){host.ui.postDelayed(this,100);return;}
            if(!reader.canScrollVertically(1))return;
            reader.scrollBy(0,Math.max(1,host.u(1)));
            host.ui.postDelayed(this,50);
        }
    };
    void stopReading(){host.ui.removeCallbacks(autoScroll);}
    private void restartReading(){
        stopReading();reader.scrollTo(0,0);
        host.ui.postDelayed(autoScroll,6000);
    }

    GuideRows(MainActivity activity,LinearLayout panel,int height,int logoWidth,int width,int seconds){
        host=activity;
        this.height=height;this.logoWidth=logoWidth;this.width=width;this.seconds=seconds;
        origin=host.gridOrigin;
        android.util.DisplayMetrics dm=host.getResources().getDisplayMetrics();
        Overlay layout=new Overlay(dm.widthPixels,dm.heightPixels,false,false);
        piconWidth=Overlay.piconWidth(host.u(100)/100f);
        piconHeight=Math.min(height,layout.listPiconHeight(host.flag("denseRows")?12:10));
        table=host.group(false);
        panel.addView(table,-1,-2);
        heading=host.txt("",17,host.light,true);
        description=host.txt("",15,host.muted,false);
        description.setSingleLine(false);
        description.setMaxLines(Integer.MAX_VALUE);
        description.setEllipsize(null);
        description.setGravity(Gravity.TOP|Gravity.START);
        description.setLineSpacing(0,1.05f);
        reader=new android.widget.ScrollView(host);
        reader.setFocusable(false);
        reader.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        reader.setVerticalScrollBarEnabled(false);
        reader.setOverScrollMode(View.OVER_SCROLL_NEVER);
        reader.addView(description,new android.widget.ScrollView.LayoutParams(-1,-2));
        // Fit complete text lines at rest; leave any spare pixels below the reader.
        reader.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int line=Math.max(1,description.getLineHeight());
            int readerHeight=b-t;
            int bottom=readerHeight%line;
            if(reader.getPaddingBottom()!=bottom)reader.setPadding(0,0,0,bottom);
        });
        details=host.group(false);
        details.setBackground(host.insetSurface());
        details.setVisibility(View.GONE);
        int inset=host.u(10);
        heading.setPadding(inset,0,inset,0);
        description.setPadding(inset,0,inset,0);
        details.addView(heading,-1,host.u(Overlay.GUIDE_TITLE));
        details.addView(reader,new LinearLayout.LayoutParams(-1,0,1f));
        int gap=host.u(Overlay.GUIDE_GAP);
        LinearLayout.LayoutParams slot=new LinearLayout.LayoutParams(-1,0,1f);
        slot.topMargin=gap;
        panel.addView(details,slot);
    }

    // Reuse the overlap between the old and new ranges. A one-row scroll
    // creates only the row entering the viewport, including its logo.
    void update(List<Integer> ids,int first,int selected,long time,boolean focus){
        int end=Math.min(first+COUNT,ids.size());
        for(int i=rows.size()-1;i>=0;i--){
            Row row=rows.get(i);
            if(row.index<first||row.index>=end||ids.get(row.index)!=row.id){
                table.removeViewAt(i);
                rows.remove(i);
            }
        }
        long now=Show.now();
        Show event=null;
        for(int index=first;index<end;index++){
            int slot=index-first;
            if(slot>=rows.size()||rows.get(slot).index!=index){
                Row row=new Row(index,ids.get(index));
                rows.add(slot,row);
                table.addView(row.view,slot,new LinearLayout.LayoutParams(-1,height));
            }
            Row row=rows.get(slot);
            List<Show> schedule=host.gridShows(row.id);
            if(row.bound!=schedule)row.bind(schedule);
            Show highlighted=row.paint(index==selected,time,focus,now);
            if(index==selected)event=highlighted;
        }
        if(event==preview)return;
        if(event!=null&&preview!=null&&event.event==preview.event&&event.start==preview.start
                &&event.channel.equals(preview.channel)&&event.title.equals(preview.title)
                &&event.description.equals(preview.description)){preview=event;return;}
        preview=event;
        stopReading();
        details.setVisibility(event==null?View.GONE:View.VISIBLE);
        if(event!=null){
            heading.setText(Words.programmeCaption(event.title,host.span(event)));
            String text=event.description;
            if(!event.subtitle.isEmpty()&&text.startsWith(event.subtitle+"\n\n"))
                text=event.subtitle+"\n"+text.substring(event.subtitle.length()+2);
            description.setText(text);
            restartReading();
        }
    }

    private int x(long time){return (int)((time-origin)*width/seconds);}
    private static final class Cell {
        final Show show;
        final TextView label;
        final int idle;
        int tone=-1;
        Cell(Show show,TextView label,int idle){this.show=show;this.label=label;this.idle=idle;}
    }

    private final class Row {
        final int index,id;
        final LinearLayout view=host.group(true);
        final FrameLayout strip=new FrameLayout(host);
        final View station,marker=new View(host);
        final ArrayList<Cell> cells=new ArrayList<>();
        List<Show> bound;
        int stationTone=-1;
        Row(int index,int id){
            this.index=index;this.id=id;
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            Logos.Icon icon=host.logo(id,host.current(id));
            icon.boxWidth=piconWidth;icon.boxHeight=piconHeight;
            station=icon;
            view.addView(station,logoWidth,height);
            view.addView(strip,width,height);
            marker.setBackgroundColor(0xffe05252);
        }
        void bind(List<Show> schedule){
            bound=schedule;
            strip.removeAllViews();
            cells.clear();
            int gap=host.u(2);
            for(Show show:schedule){
                if(show.start>=origin+seconds)break; // TVH rows are sorted by start.
                long begin=Math.max(origin,show.start),end=Math.min(origin+seconds,show.stop);
                if(end<=begin)continue;
                int left=x(begin),length=x(end)-left;
                TextView label=host.txt(host.mark(show)+" "+show.title,15,host.light,false);
                int inset=Math.min(host.u(9),Math.max(0,length/6));
                label.setPadding(inset,0,inset,0);
                cells.add(new Cell(show,label,cells.size()%2==0?RowTone.BUTTON:RowTone.ALTERNATE));
                FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.max(1,length-gap),Math.max(1,height-gap));
                lp.leftMargin=left;
                strip.addView(label,lp);
            }
            strip.addView(marker,new FrameLayout.LayoutParams(Math.max(1,host.u(1)),height,Gravity.START));
        }
        Show paint(boolean selected,long time,boolean focus,long now){
            Show current=null;
            for(Cell cell:cells){
                boolean cursor=selected&&cell.show.start<=time&&cell.show.stop>time;
                if(cursor&&current==null)current=cell.show;
                int tone=RowTone.state(cursor&&focus,cursor,cell.idle);
                if(tone!=cell.tone){
                    cell.label.setBackground(host.rowPaint(tone));
                    cell.tone=tone;
                }
            }
            int tone=RowTone.state(selected&&focus&&current==null,id==host.channel,RowTone.PLAIN);
            if(stationTone!=tone){
                station.setBackground(host.rowPaint(tone));
                stationTone=tone;
            }
            boolean visible=now>=origin&&now<origin+seconds;
            marker.setVisibility(visible?View.VISIBLE:View.GONE);
            if(visible)marker.setTranslationX(x(now));
            return current;
        }
    }
}
