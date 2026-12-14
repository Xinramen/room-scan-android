package com.roomclear.scan;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/** Perspective 3D surface editor with back-to-front drawing and nearest picking. */
public final class EditorView extends View {
    public interface Listener { void selected(int index); }
    public RoomModel model;
    public int selected=-1;
    private final Listener listener;
    private final Paint paint=new Paint(3);
    private final List<Face> faces=new ArrayList<>();
    private final ScaleGestureDetector scale;
    private float yaw=.6f,pitch=.45f,distance=7,centerX,centerY,centerZ,lastX,lastY,downX,downY;
    private boolean pinched;
    private static class Face { int index;float depth;float[] xy;Path path; }
    public EditorView(Context context,RoomModel model,Listener listener){
        super(context);this.model=model;this.listener=listener;setContentDescription("Editable 3D room. Drag to orbit, pinch to zoom, tap a surface to select.");
        resetCamera();scale=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector detector){distance=Math.max(.4f,Math.min(100,distance/detector.getScaleFactor()));pinched=true;invalidate();return true;}
        });
    }
    public void resetCamera(){
        float[] low={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE},high={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
        for(RoomModel.Surface s:model.surfaces)for(int i=0;i<s.vertices.length;i++) {int axis=i%3;low[axis]=Math.min(low[axis],s.vertices[i]);high[axis]=Math.max(high[axis],s.vertices[i]);}
        if(model.surfaces.isEmpty())return;
        centerX=(low[0]+high[0])/2;centerY=(low[1]+high[1])/2;centerZ=(low[2]+high[2])/2;
        distance=Math.max(2,Math.max(high[0]-low[0],Math.max(high[1]-low[1],high[2]-low[2]))*1.5f);invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        canvas.drawColor(Color.rgb(17,24,39));faces.clear();float focal=Math.min(getWidth(),getHeight())*.95f;
        for(int index=0;index<model.surfaces.size();index++){
            RoomModel.Surface s=model.surfaces.get(index);if(s.hidden)continue;
            Face f=new Face();f.index=index;f.xy=new float[s.vertices.length/3*2];f.path=new Path();boolean clipped=false;
            for(int i=0;i<s.vertices.length/3;i++){
                float x=s.vertices[i*3]-centerX,y=s.vertices[i*3+1]-centerY,z=s.vertices[i*3+2]-centerZ;
                float rx=(float)(Math.cos(yaw)*x-Math.sin(yaw)*z),rz=(float)(Math.sin(yaw)*x+Math.cos(yaw)*z);
                float ry=(float)(Math.cos(pitch)*y-Math.sin(pitch)*rz),depth=distance-(float)(Math.sin(pitch)*y+Math.cos(pitch)*rz);
                if(depth<.05f){clipped=true;break;}f.depth+=depth;
                float sx=getWidth()/2f+rx*focal/depth,sy=getHeight()/2f-ry*focal/depth;f.xy[2*i]=sx;f.xy[2*i+1]=sy;
                if(i==0)f.path.moveTo(sx,sy);else f.path.lineTo(sx,sy);
            }
            if(clipped)continue;f.path.close();f.depth/=s.vertices.length/3;faces.add(f);
        }
        faces.sort((a,b)->Float.compare(b.depth,a.depth));
        for(Face f:faces){RoomModel.Surface s=model.surfaces.get(f.index);paint.setStyle(Paint.Style.FILL);paint.setColor(s.color);paint.setAlpha(f.index==selected?255:190);canvas.drawPath(f.path,paint);
            paint.setAlpha(255);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(f.index==selected?5:1.5f);paint.setColor(f.index==selected?Color.rgb(94,234,212):Color.rgb(148,163,184));canvas.drawPath(f.path,paint);}
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(203,213,225));paint.setTextSize(30);canvas.drawText("Drag to orbit · Pinch to zoom · Tap to select",20,getHeight()-24,paint);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        scale.onTouchEvent(event);
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN){lastX=downX=event.getX();lastY=downY=event.getY();pinched=false;return true;}
        if(event.getActionMasked()==MotionEvent.ACTION_MOVE){
            if(event.getPointerCount()==1&&!pinched){yaw+=(event.getX()-lastX)*.008f;pitch=Math.max(-1.35f,Math.min(1.35f,pitch+(event.getY()-lastY)*.008f));invalidate();}lastX=event.getX();lastY=event.getY();return true;
        }
        if(event.getActionMasked()==MotionEvent.ACTION_UP){
            if(!pinched&&Math.hypot(event.getX()-downX,event.getY()-downY)<18){selected=-1;
                for(int i=faces.size()-1;i>=0;i--)if(RoomGeometry.contains(faces.get(i).xy,event.getX(),event.getY())){selected=faces.get(i).index;break;}
                listener.selected(selected);invalidate();performClick();}return true;
        }return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
