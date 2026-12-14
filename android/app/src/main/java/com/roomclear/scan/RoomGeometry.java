package com.roomclear.scan;

/** Platform-independent geometry shared by capture, editor and export. */
public final class RoomGeometry {
    private RoomGeometry() {}
    public static float[] transform(float[] matrix, float[] xz) {
        if (matrix.length != 16 || xz.length < 6 || xz.length % 2 != 0)
            throw new IllegalArgumentException("Invalid plane polygon");
        float[] vertices = new float[xz.length / 2 * 3];
        for (int i=0;i<xz.length/2;i++) {
            float x=xz[2*i], z=xz[2*i+1];
            for(int axis=0;axis<3;axis++) vertices[3*i+axis]=matrix[axis]*x+matrix[8+axis]*z+matrix[12+axis];
        }
        return vertices;
    }
    public static float[] normal(float[] vertices) {
        float[] n=new float[3];
        for(int i=0;i<vertices.length;i+=3) {
            int j=(i+3)%vertices.length;
            n[0]+=(vertices[i+1]-vertices[j+1])*(vertices[i+2]+vertices[j+2]);
            n[1]+=(vertices[i+2]-vertices[j+2])*(vertices[i]+vertices[j]);
            n[2]+=(vertices[i]-vertices[j])*(vertices[i+1]+vertices[j+1]);
        }
        float len=(float)Math.sqrt(n[0]*n[0]+n[1]*n[1]+n[2]*n[2]);
        if(len<1e-6f)throw new IllegalArgumentException("Degenerate surface");
        for(int i=0;i<3;i++)n[i]/=len;
        return n;
    }
    public static boolean contains(float[] xy,float x,float y) {
        boolean inside=false;
        for(int i=0,j=xy.length-2;i<xy.length;j=i,i+=2) {
            float ax=xy[i],ay=xy[i+1],bx=xy[j],by=xy[j+1];
            if((ay>y)!=(by>y)&&x<(bx-ax)*(y-ay)/(by-ay)+ax) inside=!inside;
        }
        return inside;
    }
    public static boolean ready(int horizontal,int vertical,float travel) {
        return horizontal>=1 && vertical>=3 && travel>=1f;
    }
}
