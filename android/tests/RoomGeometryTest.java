package com.roomclear.scan;

public final class RoomGeometryTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        float[] pose={1,0,0,0,0,1,0,0,0,0,1,0,2,3,4,1};
        float[] vertices=RoomGeometry.transform(pose,new float[]{-1,-1,-1,1,1,1,1,-1});
        check(vertices.length==12&&vertices[0]==1&&vertices[1]==3&&vertices[2]==3,"Plane translation and XZ mapping");
        float[] n=RoomGeometry.normal(vertices);check(Math.abs(n[1]-1)<1e-5,"Upward polygon normal");
        float[] wallPose={0,1,0,0,-1,0,0,0,0,0,1,0,2,3,4,1};
        n=RoomGeometry.normal(RoomGeometry.transform(wallPose,new float[]{-1,-1,-1,1,1,1,1,-1}));
        check(Math.abs(n[0]+1)<1e-5&&Math.abs(n[1])<1e-5,"Rotated vertical plane normal");
        check(RoomGeometry.contains(new float[]{0,0,10,0,10,10,0,10},5,5),"Pick inside polygon");
        check(!RoomGeometry.contains(new float[]{0,0,10,0,10,10,0,10},15,5),"Reject outside pick");
        check(!RoomGeometry.ready(0,4,3)&&!RoomGeometry.ready(1,2,3)&&!RoomGeometry.ready(1,3,.5f),"Missing scan evidence blocks completion");
        check(RoomGeometry.ready(1,3,1),"Coverage threshold");
        boolean rejected=false;try{RoomGeometry.normal(new float[]{0,0,0,1,0,0,2,0,0});}catch(IllegalArgumentException e){rejected=true;}
        check(rejected,"Reject degenerate plane");
        System.out.println("PASS: plane transforms, normal direction, picking, coverage gates, degenerate geometry");
    }
}
