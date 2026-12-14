package com.roomclear.scan;

import android.content.Context;
import android.opengl.*;
import android.graphics.Bitmap;
import com.google.ar.core.*;
import java.nio.*;
import java.util.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class ScanView extends GLSurfaceView implements GLSurfaceView.Renderer {
    public interface Listener { void update(RoomModel model,String guidance,boolean ready); void error(String message); }
    private final Session session;
    private final Listener listener;
    private final FloatBuffer quad=buffer(new float[]{-1,-1,1,-1,-1,1,1,1});
    private final FloatBuffer uv=buffer(new float[8]);
    private int cameraProgram,planeProgram,texture,width=1,height=1;
    private long lastUpdate;
    private float[] firstPosition;
    private float maxTravel;
    private final Map<Plane,String> ids=new HashMap<>();
    private int nextId;
    private boolean failed;
    public interface PhotoListener { void photo(Bitmap image,FourPhotoRoom.Shot shot); void failure(String message); }
    private PhotoListener photoRequest;
    private volatile boolean photoMode;
    public void setPhotoMode(){photoMode=true;}
    public void takePhoto(PhotoListener callback){queueEvent(()->photoRequest=callback);}
    public ScanView(Context context,Session session,Listener listener){
        super(context);this.session=session;this.listener=listener;
        setEGLContextClientVersion(2);setPreserveEGLContextOnPause(true);setRenderer(this);
        setContentDescription("Live room scanning camera with detected surface outlines");
    }
    private static FloatBuffer buffer(float[] values){FloatBuffer b=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(values).position(0);return b;}
    private static int shader(int kind,String source){int s=GLES20.glCreateShader(kind);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetShaderInfoLog(s));return s;}
    private static int program(String vertex,String fragment){int p=GLES20.glCreateProgram();GLES20.glAttachShader(p,shader(GLES20.GL_VERTEX_SHADER,vertex));GLES20.glAttachShader(p,shader(GLES20.GL_FRAGMENT_SHADER,fragment));GLES20.glLinkProgram(p);int[] ok=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));return p;}
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        try{
            cameraProgram=program("attribute vec2 p;attribute vec2 t;varying vec2 uv;void main(){gl_Position=vec4(p,0.,1.);uv=t;}","#extension GL_OES_EGL_image_external : require\nprecision mediump float;uniform samplerExternalOES image;varying vec2 uv;void main(){gl_FragColor=texture2D(image,uv);}");
            planeProgram=program("attribute vec3 p;uniform mat4 mvp;void main(){gl_Position=mvp*vec4(p,1.);}","precision mediump float;uniform vec4 color;void main(){gl_FragColor=color;}");
            int[] textures=new int[1];GLES20.glGenTextures(1,textures,0);texture=textures[0];GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
        }catch(Exception e){failed=true;post(()->listener.error("Graphics initialization failed: "+e.getMessage()));}
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){width=w;height=h;GLES20.glViewport(0,0,w,h);}
    private void attribute(int prog,String name,int size,FloatBuffer values){int location=GLES20.glGetAttribLocation(prog,name);values.position(0);GLES20.glEnableVertexAttribArray(location);GLES20.glVertexAttribPointer(location,size,GLES20.GL_FLOAT,false,0,values);}
    @Override public void onDrawFrame(GL10 gl){
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);if(failed)return;
        try{
            session.setDisplayGeometry(getDisplay().getRotation(),width,height);session.setCameraTextureName(texture);Frame frame=session.update();
            if(frame.getTimestamp()!=0){
                quad.position(0);uv.position(0);frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,quad,Coordinates2d.TEXTURE_NORMALIZED,uv);
                GLES20.glDisable(GLES20.GL_DEPTH_TEST);GLES20.glUseProgram(cameraProgram);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);GLES20.glUniform1i(GLES20.glGetUniformLocation(cameraProgram,"image"),0);
                attribute(cameraProgram,"p",2,quad);attribute(cameraProgram,"t",2,uv);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
            }
            Camera camera=frame.getCamera();long now=System.currentTimeMillis();
            if(camera.getTrackingState()!=TrackingState.TRACKING){
                if(photoRequest!=null){PhotoListener request=photoRequest;photoRequest=null;post(()->request.failure("Tracking is not ready. Move slowly while aiming at a textured floor, doorway or furniture edge, then hold still."));}
                if(now-lastUpdate>500){lastUpdate=now;post(()->listener.update(null,"Tracking paused. Move slowly and aim at a textured, well-lit surface.",false));}return;
            }
            float[] position=camera.getPose().getTranslation();if(firstPosition==null)firstPosition=position;
            float travel=0;for(int i=0;i<3;i++)travel+=(position[i]-firstPosition[i])*(position[i]-firstPosition[i]);maxTravel=Math.max(maxTravel,(float)Math.sqrt(travel));
            float[] view=new float[16],projection=new float[16],vp=new float[16];camera.getViewMatrix(view,0);camera.getProjectionMatrix(projection,0,.05f,100);Matrix.multiplyMM(vp,0,projection,0,view,0);
            if(photoRequest!=null){
                PhotoListener request=photoRequest;photoRequest=null;
                if(frame.getTimestamp()==0){post(()->request.failure("Camera image is not ready."));return;}
                float[] inverse=new float[16];if(!Matrix.invertM(inverse,0,vp,0)){post(()->request.failure("Camera calibration unavailable. Retry."));return;}
                ByteBuffer pixels=ByteBuffer.allocateDirect(width*height*4).order(ByteOrder.nativeOrder());GLES20.glReadPixels(0,0,width,height,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,pixels);
                int error=GLES20.glGetError();
                if(error!=GLES20.GL_NO_ERROR){post(()->request.failure("Could not capture the camera image. Retry."));return;}
                int[] argb=new int[width*height];for(int y=0;y<height;y++)for(int x=0;x<width;x++){int i=((height-1-y)*width+x)*4;argb[y*width+x]=0xff000000|((pixels.get(i)&255)<<16)|((pixels.get(i+1)&255)<<8)|(pixels.get(i+2)&255);}
                Bitmap image=Bitmap.createBitmap(argb,width,height,Bitmap.Config.ARGB_8888);
                FourPhotoRoom.Shot shot=new FourPhotoRoom.Shot("pending",width,height,frame.getTimestamp(),position,inverse);
                post(()->request.photo(image,shot));
            }
            if(photoMode){if(now-lastUpdate>500){lastUpdate=now;post(()->listener.update(null,"Motion tracking ready. Hold still and fit all four target-wall junctions in the frame.",true));}return;}
            RoomModel model=new RoomModel();int horizontal=0,vertical=0;
            GLES20.glUseProgram(planeProgram);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(planeProgram,"mvp"),1,false,vp,0);GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            for(Plane plane:session.getAllTrackables(Plane.class)){
                if(plane.getSubsumedBy()!=null||plane.getTrackingState()==TrackingState.STOPPED||plane.getExtentX()*plane.getExtentZ()<.15f)continue;
                FloatBuffer polygon=plane.getPolygon();if(polygon.remaining()<6)continue;float[] xz=new float[polygon.remaining()];polygon.get(xz);
                float[] matrix=new float[16];plane.getCenterPose().toMatrix(matrix,0);float[] vertices=RoomGeometry.transform(matrix,xz);
                try{RoomGeometry.normal(vertices);}catch(IllegalArgumentException ignored){continue;}
                String kind="Horizontal candidate";int color=0xff9ca3af;
                if(plane.getType()==Plane.Type.VERTICAL){vertical++;kind="Wall candidate";color=0xffb9c7df;}
                else if(plane.getType()==Plane.Type.HORIZONTAL_UPWARD_FACING){horizontal++;kind="Floor / tabletop candidate";color=0xffbba98b;}
                else {kind="Ceiling / underside candidate";color=0xffe2e8f0;}
                String id=ids.get(plane);if(id==null){id="plane_"+(nextId++);ids.put(plane,id);}
                model.surfaces.add(new RoomModel.Surface(id,kind,vertices,color));
                attribute(planeProgram,"p",3,buffer(vertices));GLES20.glUniform4f(GLES20.glGetUniformLocation(planeProgram,"color"),.2f,.95f,.8f,.16f);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN,0,vertices.length/3);
                GLES20.glUniform4f(GLES20.glGetUniformLocation(planeProgram,"color"),.3f,1,.85f,.9f);GLES20.glDrawArrays(GLES20.GL_LINE_LOOP,0,vertices.length/3);
            }
            GLES20.glDisable(GLES20.GL_BLEND);
            if(now-lastUpdate>500){lastUpdate=now;boolean ready=RoomGeometry.ready(horizontal,vertical,maxTravel);model.partial=!ready;
                String message=String.format(Locale.US,"%d wall candidates · %d floor candidates\n%s",vertical,horizontal,horizontal==0?"Aim down and move sideways to find the floor.":vertical<3?"Walk around the room and aim at more walls.":maxTravel<1?"Walk farther to improve the scan.":"Coverage target reached. Check all corners before finishing.");
                post(()->listener.update(model,message,ready));}
        }catch(Exception e){failed=true;post(()->listener.error("Scanning stopped: "+e.getClass().getSimpleName()+". Return home and retry."));}
    }
}
