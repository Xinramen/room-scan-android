package com.roomclear.scan;

import org.junit.Test;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import static org.junit.Assert.*;

public class FourPhotoRoomTest {
    private static float[] multiply(float[] a,float[] b){float[] c=new float[16];for(int col=0;col<4;col++)for(int row=0;row<4;row++)for(int k=0;k<4;k++)c[col*4+row]+=a[k*4+row]*b[col*4+k];return c;}
    private List<FourPhotoRoom.Shot> fixture(){
        List<FourPhotoRoom.Shot> shots=new ArrayList<>();float[][] origins={{.5f,1.4f,.5f},{3.5f,1.4f,.5f},{3.5f,1.4f,4.5f},{.5f,1.4f,4.5f}};
        float a=-51f/49,b=-100f/49;float[] inverseProjection={1,0,0,0,0,1,0,0,0,0,0,1/b,0,0,-1,a/b};
        for(int i=0;i<4;i++){
            float[] o=origins[i];boolean south=i<2;float r=south?-1:1,back=south?-1:1;
            float[] pose={r,0,0,0,0,1,0,0,0,0,back,0,o[0],o[1],o[2],1};
            FourPhotoRoom.Shot s=new FourPhotoRoom.Shot("view-"+(i+1)+".jpg",1000,1000,i,o,multiply(pose,inverseProjection));
            float[][] target=south?new float[][]{{4,0,5},{0,0,5},{0,2.6f,5},{4,2.6f,5}}:new float[][]{{0,0,0},{4,0,0},{4,2.6f,0},{0,2.6f,0}};
            for(float[] p:target){float depth=south?p[2]-o[2]:o[2]-p[2];float x=(p[0]-o[0])*r,y=p[1]-o[1];s.taps.add(new float[]{500*(1+x/depth),500*(1-y/depth)});}shots.add(s);
        }return shots;
    }
    @Test public void reconstructCalibratedFourViewRoom()throws Exception{
        RoomModel m=FourPhotoRoom.build(fixture(),123);assertFalse(m.partial);assertEquals(6,m.surfaces.size());
        float[] floor=m.surfaces.get(0).vertices;assertArrayEquals(new float[]{4,0,5,0,0,5,0,0,0,4,0,0},floor,.002f);
        for(int i=1;i<m.surfaces.size();i++)for(int j=1;j<m.surfaces.get(i).vertices.length;j+=3){float y=m.surfaces.get(i).vertices[j];assertTrue(Math.abs(y)<.002||Math.abs(y-2.6)<.002);}
        assertEquals(4,m.capture.getJSONArray("shots").length());assertTrue(m.capture.getDouble("maxRayGapMetres")<.002);
    }
    @Test public void rejectRepeatedPositionAndMismatchedCorners()throws Exception{
        List<FourPhotoRoom.Shot> shots=fixture();System.arraycopy(shots.get(0).origin,0,shots.get(1).origin,0,3);
        try{FourPhotoRoom.build(shots,123);fail("Repeated position accepted");}catch(IllegalArgumentException expected){}
        shots=fixture();Collections.swap(shots.get(1).taps,0,1);
        try{FourPhotoRoom.build(shots,123);fail("Mismatched corners accepted");}catch(IllegalArgumentException expected){}
    }
    @Test public void rejectParallelAndDisagreeingRays(){
        try{FourPhotoRoom.triangulate(new float[]{0,0,0},new float[]{0,0,1},new float[]{1,0,0},new float[]{0,0,1});fail();}catch(IllegalArgumentException expected){}
        try{FourPhotoRoom.triangulate(new float[]{0,1,0},new float[]{1,-1,5},new float[]{2,1,0},new float[]{-1,1,5});fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void keepCaptureMetadataAcrossIndependentSnapshot()throws Exception{
        RoomModel m=FourPhotoRoom.build(fixture(),123),copy=m.copy();copy.capture.put("folder","changed");assertEquals("capture-123",m.capture.getString("folder"));assertTrue(copy.source.contains("Four-photo"));
    }
    @Test public void exportAllFourPhotosWithCalibration()throws Exception{
        RoomModel m=FourPhotoRoom.build(fixture(),123);File root=Files.createTempDirectory("room-capture-test").toFile(),folder=new File(root,"capture-123");assertTrue(folder.mkdir());
        try{
            for(int i=1;i<=4;i++)Files.write(new File(folder,"view-"+i+".jpg").toPath(),new byte[]{1,2,3});
            ByteArrayOutputStream out=new ByteArrayOutputStream();m.exportZip(out,root);Set<String> entries=new HashSet<>();
            try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry e;while((e=zip.getNextEntry())!=null)entries.add(e.getName());}
            assertEquals(8,entries.size());assertTrue(entries.contains("capture-123/view-4.jpg"));
        }finally{for(File f:Objects.requireNonNull(folder.listFiles()))f.delete();folder.delete();root.delete();}
    }
}
