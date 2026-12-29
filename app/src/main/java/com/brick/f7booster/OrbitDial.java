package com.brick.f7booster;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Snapshot of Android available memory as a fraction of total RAM. */
final class OrbitDial extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int percent=-1;
    OrbitDial(Context context){
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    }
    static int percentage(long available,long total){
        return total<=0 || available<0 || available>total ? -1 : (int)Math.round(100.0*available/total);
    }
    void reading(int value){percent=value;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float r=Math.min(getWidth(),getHeight())*.49f;
        c.translate(getWidth()/2f,getHeight()/2f);
        pen.setStrokeWidth(r*.061f);
        pen.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<50;i++){
            c.save();
            c.rotate(-147+i*6);
            pen.setColor(i*2<percent?0xff21223c:0x3821223c);
            c.drawLine(0,-r*.77f,0,-r*.95f,pen);
            c.restore();
        }
        pen.setColor(0xff191932);
        pen.setTextSize(r*.45f);
        c.drawText(percent<0?"—":percent+"%",0,r*.12f,pen);
    }
}
