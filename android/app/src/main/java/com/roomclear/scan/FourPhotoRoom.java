package com.roomclear.scan;

import org.json.*;
import java.util.*;

/** Two tracked views per target wall; no detected surfaces are required. */
public final class FourPhotoRoom {
    public static final String[] STEPS={
        "Photo 1/4: stand near a starting corner. Face the opposite wall. Fit BOTH floor corners and BOTH ceiling corners in the frame.",
        "Photo 2/4: move along your starting wall to its other corner. Photograph the SAME wall and same four junctions as photo 1.",
        "Photo 3/4: walk to the next corner around the room. Turn toward the wall you originally stood beside. Fit all four junctions.",
        "Photo 4/4: walk to the final corner. Photograph the SAME starting wall and same four junctions as photo 3."
    };
    public static final String[] LABELS={"floor-left corner","floor-right corner","ceiling-right corner","ceiling-left corner"};
    public static final class Shot {
        public final String image;
        public final int width,height;
        public final long timestamp;
        public final float[] origin,inverseVP;
        public final List<float[]> taps=new ArrayList<>();
        public Shot(String image,int width,int height,long timestamp,float[] origin,float[] inverseVP){
            if(width<1||height<1||origin.length!=3||inverseVP.length!=16)throw new IllegalArgumentException("Invalid camera capture");
            this.image=image;this.width=width;this.height=height;this.timestamp=timestamp;this.origin=origin.clone();this.inverseVP=inverseVP.clone();
        }
        public float[] direction(int index){float[] p=taps.get(index);return ray(inverseVP,origin,p[0]/width*2-1,1-p[1]/height*2);}
        public JSONObject json()throws JSONException{
            JSONArray points=new JSONArray();for(float[] p:taps)points.put(array(p));
            return new JSONObject().put("image",image).put("width",width).put("height",height).put("timestampNanos",timestamp).put("cameraOrigin",array(origin)).put("inverseViewProjectionColumnMajor",array(inverseVP)).put("cornersFloorLeftClockwise",points);
        }
    }
    private static JSONArray array(float[] f)throws JSONException{JSONArray a=new JSONArray();for(float n:f)a.put(n);return a;}
    private static double dot(float[] a,float[] b){return (double)a[0]*b[0]+(double)a[1]*b[1]+(double)a[2]*b[2];}
    private static float[] unit(float[] d){double len=Math.sqrt(dot(d,d));if(len<1e-8||!Double.isFinite(len))throw new IllegalArgumentException("Invalid camera ray");return new float[]{(float)(d[0]/len),(float)(d[1]/len),(float)(d[2]/len)};}
    public static float[] ray(float[] inverse,float[] origin,float x,float y){
        float[] clip={x,y,-1,1},p=new float[4];for(int r=0;r<4;r++)for(int c=0;c<4;c++)p[r]+=inverse[c*4+r]*clip[c];
        if(Math.abs(p[3])<1e-8)throw new IllegalArgumentException("Invalid camera projection");return unit(new float[]{p[0]/p[3]-origin[0],p[1]/p[3]-origin[1],p[2]/p[3]-origin[2]});
    }
    /** Returns xyz, closest-ray gap and triangulation angle in degrees. */
    public static float[] triangulate(float[] a,float[] da,float[] b,float[] db){
        da=unit(da);db=unit(db);float[] w={a[0]-b[0],a[1]-b[1],a[2]-b[2]};
        if(Math.sqrt(dot(w,w))<.35)throw new IllegalArgumentException("The paired photos were taken too close together. Move to the other end of the wall before taking the second photo.");
        double cosine=Math.max(-1,Math.min(1,dot(da,db))),denom=1-cosine*cosine;
        double angle=Math.toDegrees(Math.acos(cosine));
        if(denom<.0012)throw new IllegalArgumentException("Not enough viewpoint change. Retake the pair from farther-apart corners, aiming at the same target wall.");
        double d=dot(da,w),e=dot(db,w),ta=(cosine*e-d)/denom,tb=(e-cosine*d)/denom;
        if(ta<.2||tb<.2||ta>40||tb>40)throw new IllegalArgumentException("Matched corners intersect behind or too far from the camera. Check the corner order and target wall in both photos.");
        float[] p=new float[5];double gap=0;for(int i=0;i<3;i++){double pa=a[i]+ta*da[i],pb=b[i]+tb*db[i];p[i]=(float)((pa+pb)/2);gap+=(pa-pb)*(pa-pb);}
        p[3]=(float)Math.sqrt(gap);p[4]=(float)angle;
        if(p[3]>.15)throw new IllegalArgumentException("The matching rays disagree. Retake the photos or mark the same physical corner more carefully.");return p;
    }
    public static RoomModel build(List<Shot> shots,long created)throws Exception{
        if(shots.size()!=4)throw new IllegalArgumentException("Capture all four photos first.");
        float[][] points=new float[8][];float maxGap=0,minAngle=180;
        for(int pair=0;pair<2;pair++){
            Shot a=shots.get(pair*2),b=shots.get(pair*2+1);
            if(a.taps.size()!=4||b.taps.size()!=4)throw new IllegalArgumentException("Mark all four junctions in every photo.");
            for(int i=0;i<4;i++){points[pair*4+i]=triangulate(a.origin,a.direction(i),b.origin,b.direction(i));maxGap=Math.max(maxGap,points[pair*4+i][3]);minAngle=Math.min(minAngle,points[pair*4+i][4]);}
        }
        RoomModel model=fitShell(points);model.created=created;model.source="Four-photo triangulated shell; user-marked corners; estimated geometry";
        JSONArray views=new JSONArray();for(Shot shot:shots)views.put(shot.json());
        model.capture=new JSONObject().put("method","four-photo-two-wall-triangulation-v1").put("folder","capture-"+created).put("shots",views).put("maxRayGapMetres",maxGap).put("minRayAngleDegrees",minAngle).put("fittingAssumptions","Four walls, level floor, flat ceiling and vertical corners; not forced to right angles.");
        return model;
    }
    public static RoomModel fitShell(float[][] p){
        int[] floor={0,1,4,5},top={3,2,7,6};float fy=0,cy=0;
        for(int i=0;i<4;i++){fy+=p[floor[i]][1]/4;cy+=p[top[i]][1]/4;}
        if(cy-fy<1.5||cy-fy>6.5)throw new IllegalArgumentException("Ceiling height is implausible. Check floor/ceiling labels and capture again.");
        float[][] corners=new float[4][3];
        for(int i=0;i<4;i++){
            float[] f=p[floor[i]],t=p[top[i]];
            if(Math.abs(f[1]-fy)>.2||Math.abs(t[1]-cy)>.2||Math.hypot(f[0]-t[0],f[2]-t[2])>.25)throw new IllegalArgumentException("The corners do not form a level room with vertical walls. Check all marks or use a room with a flat ceiling.");
            corners[i]=new float[]{(f[0]+t[0])/2,fy,(f[2]+t[2])/2};
        }
        double sign=0,area=0;
        for(int i=0;i<4;i++){
            float[] a=corners[i],b=corners[(i+1)%4],c=corners[(i+2)%4];double cross=(b[0]-a[0])*(c[2]-b[2])-(b[2]-a[2])*(c[0]-b[0]);
            if(Math.abs(cross)<.1||(sign!=0&&Math.signum(cross)!=Math.signum(sign)))throw new IllegalArgumentException("The room outline is crossed or too narrow. Photos 1/2 must show one wall; photos 3/4 must show its opposite wall.");
            sign=cross;double edge=Math.hypot(b[0]-a[0],b[2]-a[2]);if(edge<.5||edge>30)throw new IllegalArgumentException("Room edges are implausible. Check your captures.");area+=a[0]*b[2]-b[0]*a[2];
        }
        if(Math.abs(area)/2<1)throw new IllegalArgumentException("Room area is too small. Check your captures.");
        RoomModel m=new RoomModel();m.partial=false;float[] f=new float[12],ceiling=new float[12];
        for(int i=0;i<4;i++){System.arraycopy(corners[i],0,f,i*3,3);float[] t=corners[3-i].clone();t[1]=cy;System.arraycopy(t,0,ceiling,i*3,3);}
        m.surfaces.add(new RoomModel.Surface("floor","Floor",f,0xffbba98b));m.surfaces.add(new RoomModel.Surface("ceiling","Ceiling",ceiling,0xffe2e8f0));
        for(int i=0;i<4;i++){float[] a=corners[i],b=corners[(i+1)%4];m.surfaces.add(new RoomModel.Surface("wall-"+(i+1),"Wall "+(i+1),new float[]{a[0],fy,a[2],a[0],cy,a[2],b[0],cy,b[2],b[0],fy,b[2]},0xffb9c7df));}
        return m;
    }
}
