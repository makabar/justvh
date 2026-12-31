package de.tvprobe;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

/** Camera stream fills the full inner width. The popup grows with the video.
 * A tall stream may require a narrower popup to keep the footer on the screen. */
final class CameraPopup extends LinearLayout {
    private View video;
    private double ratio=16d/9;
    private final int preferredWidth;
    public CameraPopup(Context context){this(context,context.getResources().getDisplayMetrics().widthPixels);}
    CameraPopup(Context context,int width){
        super(context);
        preferredWidth=width;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
    }
    void stream(View frame,double aspect){
        video=frame;
        aspect(aspect);
    }
    void aspect(double next){
        if(CameraFit.valid(next)&&Math.abs(ratio-next)>0.000001){
            ratio=next;
            requestLayout();
        }
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(video==null){
            super.onMeasure(widthSpec,heightSpec);
            return;
        }
        int width=MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED
            ?preferredWidth:Math.min(preferredWidth,MeasureSpec.getSize(widthSpec));
        int maxHeight=MeasureSpec.getMode(heightSpec)==MeasureSpec.UNSPECIFIED
            ?Integer.MAX_VALUE:MeasureSpec.getSize(heightSpec);
        if(video.getVisibility()==GONE){
            super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),heightSpec);
            return;
        }
        int padding=getPaddingLeft()+getPaddingRight();
        int inner=Math.max(1,width-padding);
        // Measure the real title, margins, message and countdown. With a normal
        // landscape stream this is a single pass. If a portrait stream overflows,
        // remeasure because the message can wrap to as many as four lines.
        for(int pass=0;pass<6;pass++){
            int height=CameraFit.videoHeight(inner,ratio);
            video.getLayoutParams().height=height;
            int exactWidth=MeasureSpec.makeMeasureSpec(inner+padding,MeasureSpec.EXACTLY);
            super.onMeasure(exactWidth,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            if(getMeasuredHeight()<=maxHeight)return;
            int other=getMeasuredHeight()-height;
            int next=CameraFit.fitWidth(inner,maxHeight-other,ratio);
            if(next>=inner)break;
            inner=next;
        }
        // A parent shorter than the text and controls alone cannot fit the image.
        video.getLayoutParams().height=CameraFit.videoHeight(inner,ratio);
        super.onMeasure(MeasureSpec.makeMeasureSpec(inner+padding,MeasureSpec.EXACTLY),heightSpec);
    }
}
