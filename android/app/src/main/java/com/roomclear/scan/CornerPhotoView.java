package com.roomclear.scan;

import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Shows the exact display-oriented capture and keeps taps in image pixels. */
public final class CornerPhotoView extends View {
    private final Bitmap photo;
    private final FourPhotoRoom.Shot shot;
    private final Runnable changed;
    private final Paint paint=new Paint(3);
    private final RectF rect=new RectF();
    public CornerPhotoView(Context context,Bitmap photo,FourPhotoRoom.Shot shot,Runnable changed){super(context);this.photo=photo;this.shot=shot;this.changed=changed;setContentDescription("Tap four visible target-wall junctions: floor-left, floor-right, ceiling-right, ceiling-left");}
    public void undo(){if(!shot.taps.isEmpty())shot.taps.remove(shot.taps.size()-1);changed.run();invalidate();}
    @Override protected void onDraw(Canvas canvas){
        canvas.drawColor(0xff111827);float scale=Math.min(getWidth()/(float)shot.width,getHeight()/(float)shot.height);float w=shot.width*scale,h=shot.height*scale;rect.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);canvas.drawBitmap(photo,null,rect,paint);
        Path outline=new Path();int i=0;for(float[] p:shot.taps){float x=rect.left+p[0]*scale,y=rect.top+p[1]*scale;if(i==0)outline.moveTo(x,y);else outline.lineTo(x,y);paint.setColor(0xff5eead4);paint.setStyle(Paint.Style.FILL);canvas.drawCircle(x,y,13,paint);paint.setColor(Color.BLACK);paint.setTextSize(24);canvas.drawText(Integer.toString(++i),x-6,y+8,paint);}
        if(shot.taps.size()==4)outline.close();paint.setColor(0xff5eead4);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);canvas.drawPath(outline,paint);paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean onTouchEvent(MotionEvent event){if(event.getAction()==MotionEvent.ACTION_UP&&shot.taps.size()<4&&rect.contains(event.getX(),event.getY())){float x=(event.getX()-rect.left)/rect.width()*shot.width,y=(event.getY()-rect.top)/rect.height()*shot.height;shot.taps.add(new float[]{x,y});changed.run();invalidate();performClick();}return true;}
    @Override public boolean performClick(){super.performClick();return true;}
}
