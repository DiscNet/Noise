package com.discnet.noise;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.SeekBar;

/** Noise! workspace styling: opaque neutral surfaces, restrained typography, no glass. */
public final class EditorTheme {
    public static final int INK=0xfff6f3f8, MUTED=0xffb7afc1;
    public static final int CANVAS=0xff100f14, SURFACE=0xff1b1921, RAISED=0xff29252f;
    public static final int ACCENT=0xffd8b4f8, ON_ACCENT=0xff291a35;
    static final int LINE=0xff36323d;
    static final int PAPER=0xfff4f0f5;
    static final int LIME=ACCENT, CYAN=0xffb79ad9, VIOLET=0xffa986d4;
    static int dp(Context context,float n){
        return Math.round(n*context.getResources().getDisplayMetrics().density);
    }
    static GradientDrawable panel(Context context,int first,int second,float radius,int border){
        GradientDrawable d=new GradientDrawable();
        d.setColor(first);
        d.setCornerRadius(dp(context,radius));
        // No colored bevels, inner reflections, gradients or transparency tricks.
        if((border>>>24)>0x50)d.setStroke(dp(context,1),0xff38343f);
        return d;
    }
    static RippleDrawable touchSurface(Context c, int fill, float radius) {
        int feedback = fill == ACCENT ? 0x33000000 : 0x30ffffff;
        return new RippleDrawable(ColorStateList.valueOf(feedback), panel(c, fill, 0, radius, 0), null);
    }
    static void button(View view,boolean primary){
        Context c=view.getContext();
        GradientDrawable background=panel(c,primary?ACCENT:RAISED,0,8,0);
        view.setBackground(new RippleDrawable(
            ColorStateList.valueOf(primary?0x33000000:0x28ffffff),background,null));
        view.setMinimumHeight(dp(c,48));
        view.setPadding(dp(c,7),dp(c,5),dp(c,7),dp(c,5));
    }
    static final class Backdrop extends FrameLayout {
        Backdrop(Context context){
            super(context);
            setBackgroundColor(CANVAS);
        }
    }
    /** Compatibility name for older views; returns an opaque flat panel. */
    static Drawable surface(Context context,float radius){
        return panel(context,SURFACE,SURFACE,radius,0);
    }
    /** Compatibility name for older views; returns an opaque flat panel. */
    static Drawable buttonSurface(Context context,float radius,boolean primary){
        return panel(context,primary?ACCENT:RAISED,0,radius,0);
    }
    static final class Slider extends SeekBar {
        private int neutralProgress;
        private float thumbRadius=6f;
        void neutral(int n){neutralProgress=n;invalidate();}
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Slider(Context context,int accent){
            super(context);
            setMax(200);setProgress(100);
            setPadding(dp(context,12),0,dp(context,12),0);
            GradientDrawable thumb=new GradientDrawable();
            thumb.setColor(Color.TRANSPARENT);
            thumb.setSize(dp(context,18),dp(context,18));
            setThumb(thumb);setThumbOffset(dp(context,9));
            setSplitTrack(false);
            setMinimumHeight(dp(context,37));
        }
        @Override protected synchronized void onDraw(Canvas canvas){
            float left=getPaddingLeft(),right=getWidth()-getPaddingRight();
            float y=getHeight()*.5f;
            float x=left+(right-left)*getProgress()/Math.max(1,getMax());
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dp(getContext(),1));
            paint.setColor(0xff615b68);
            for(int i=0;i<=20;i++){
                float tickX=left+(right-left)*i/20f;
                float mark=dp(getContext(),i%5==0?5:2);
                canvas.drawLine(tickX,y+dp(getContext(),7),tickX,y+dp(getContext(),7)+mark,paint);
            }
            paint.setStrokeWidth(dp(getContext(),3));
            paint.setColor(0xff736e79);
            canvas.drawLine(left,y,right,y,paint);
            float neutralX=left+(right-left)*neutralProgress/Math.max(1,getMax());
            paint.setColor(0xffa89ab6);
            canvas.drawCircle(neutralX,y,dp(getContext(),2f),paint);
            paint.setColor(isEnabled()?LIME:0xff737780);
            canvas.drawLine(neutralX,y,x,y,paint);
            paint.setColor(0x339f75ca);
            float goal=isPressed()?8f:6.5f;
            thumbRadius=android.animation.ValueAnimator.areAnimatorsEnabled()?thumbRadius+(goal-thumbRadius)*.27f:goal;
            canvas.drawCircle(x,y,dp(getContext(),thumbRadius+3f),paint);
            paint.setColor(0xffeee2f9);
            canvas.drawCircle(x,y,dp(getContext(),thumbRadius),paint);
            if(Math.abs(goal-thumbRadius)>.15f)postInvalidateOnAnimation();
        }
    }
}
