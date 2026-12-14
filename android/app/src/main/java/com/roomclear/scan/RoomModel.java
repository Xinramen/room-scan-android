package com.roomclear.scan;

import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

public final class RoomModel {
    public static final class Surface {
        public String id, kind;
        public float[] vertices;
        public int color;
        public boolean hidden;
        Surface(String id,String kind,float[] vertices,int color) {
            this.id=id;this.kind=kind;this.vertices=vertices;this.color=color;
        }
    }
    public final List<Surface> surfaces=new ArrayList<>();
    public boolean partial=true;
    public String source="ARCore detected plane candidates; no semantic classification";
    public JSONObject capture;
    public long created=System.currentTimeMillis();
    public RoomModel copy() {
        try{return fromJson(toJson());}catch(JSONException e){throw new IllegalStateException(e);}
    }
    public JSONObject toJson() throws JSONException {
        JSONObject root=new JSONObject().put("schemaVersion",1).put("units","metres")
            .put("coordinates","right-handed; Y up; ARCore world origin")
            .put("created",created).put("partial",partial)
            .put("source",source);
        if(capture!=null)root.put("capture",capture);
        JSONArray items=new JSONArray();
        for(Surface s:surfaces){JSONArray v=new JSONArray();for(float f:s.vertices)v.put(f);
            items.put(new JSONObject().put("id",s.id).put("kind",s.kind).put("vertices",v).put("color",s.color).put("hidden",s.hidden));}
        return root.put("surfaces",items);
    }
    public static RoomModel fromJson(JSONObject root) throws JSONException {
        if(root.getInt("schemaVersion")!=1)throw new JSONException("Unsupported project version");
        RoomModel m=new RoomModel();m.created=root.getLong("created");m.partial=root.getBoolean("partial");
        m.source=root.optString("source",m.source);JSONObject metadata=root.optJSONObject("capture");m.capture=metadata==null?null:new JSONObject(metadata.toString());
        JSONArray a=root.getJSONArray("surfaces");
        if(a.length()>1000)throw new JSONException("Too many surfaces");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);JSONArray v=o.getJSONArray("vertices");
            if(v.length()<9||v.length()%3!=0||v.length()>30000)throw new JSONException("Invalid polygon");
            float[] points=new float[v.length()];for(int j=0;j<points.length;j++){
                points[j]=(float)v.getDouble(j);if(!Float.isFinite(points[j]))throw new JSONException("Invalid coordinate");}
            RoomGeometry.normal(points);
            Surface s=new Surface(o.getString("id"),o.getString("kind"),points,o.getInt("color"));s.hidden=o.getBoolean("hidden");m.surfaces.add(s);
        }
        return m;
    }
    public void exportZip(OutputStream output) throws Exception {
        exportZip(output,null);
    }
    public void exportZip(OutputStream output,File filesDirectory) throws Exception {
        StringBuilder obj=new StringBuilder("# Room Scan; metres; Y up; estimated geometry\nmtllib room.mtl\n");
        StringBuilder mtl=new StringBuilder();int base=1,index=0;
        for(Surface s:surfaces){if(s.hidden)continue;String name="surface_"+(index++);
            obj.append("o ").append(name).append("\nusemtl ").append(name).append('\n');
            for(int i=0;i<s.vertices.length;i+=3)obj.append(String.format(Locale.US,"v %.6f %.6f %.6f%n",s.vertices[i],s.vertices[i+1],s.vertices[i+2]));
            // ARCore plane boundaries are convex. Export explicit triangle fans.
            for(int i=1;i<s.vertices.length/3-1;i++)obj.append("f ").append(base).append(' ').append(base+i).append(' ').append(base+i+1).append('\n');
            base+=s.vertices.length/3;
            mtl.append(String.format(Locale.US,"newmtl %s%nKd %.4f %.4f %.4f%nd 1%nillum 1%n%n",name,((s.color>>16)&255)/255f,((s.color>>8)&255)/255f,(s.color&255)/255f));
        }
        try(ZipOutputStream zip=new ZipOutputStream(output)){
            entry(zip,"room.obj",obj.toString());entry(zip,"room.mtl",mtl.toString());entry(zip,"project.json",toJson().toString(2));
            if(capture!=null&&filesDirectory!=null){
                String folder=capture.getString("folder");if(!folder.matches("capture-[0-9]+"))throw new IOException("Invalid capture folder");
                JSONArray shots=capture.getJSONArray("shots");
                for(int i=0;i<shots.length();i++){
                    String name=shots.getJSONObject(i).getString("image");if(!name.matches("view-[1-4]\\.jpg"))throw new IOException("Invalid capture image");
                    File photo=new File(new File(filesDirectory,folder),name);zip.putNextEntry(new ZipEntry(folder+"/"+name));try(InputStream in=new FileInputStream(photo)){byte[] block=new byte[16384];int n;while((n=in.read(block))!=-1)zip.write(block,0,n);}zip.closeEntry();
                }
            }
            entry(zip,"README.txt","Room Scan\nUnits: metres. Y up. OBJ import: Forward -Z, Up Y.\nEstimated geometry; inspect the source and fitting assumptions in project.json.\nExtract all files together, then import room.obj into Blender.\nproject.json retains hidden surfaces, editor colours and capture metadata when available.\n");
        }
    }
    private static void entry(ZipOutputStream zip,String name,String text)throws IOException{
        zip.putNextEntry(new ZipEntry(name));zip.write(text.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
    }
}
