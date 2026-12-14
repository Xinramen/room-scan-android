package com.roomclear.scan;

import org.junit.Test;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import static org.junit.Assert.*;

public class RoomModelTest {
    private RoomModel fixture(){
        RoomModel m=new RoomModel();m.partial=false;
        m.surfaces.add(new RoomModel.Surface("floor","Floor candidate",new float[]{0,0,0,0,0,2,2,0,2,2,0,0},0xffabcdef));
        RoomModel.Surface wall=new RoomModel.Surface("wall","Wall candidate",new float[]{0,0,0,2,0,0,2,2,0,0,2,0},0xff112233);wall.hidden=true;m.surfaces.add(wall);return m;
    }
    @Test public void roundtripAndIndependentUndoCopy()throws Exception{
        RoomModel m=fixture(),copy=m.copy();assertEquals(2,copy.surfaces.size());assertFalse(copy.partial);assertTrue(copy.surfaces.get(1).hidden);
        copy.surfaces.get(0).vertices[0]=9;assertEquals(0,m.surfaces.get(0).vertices[0],0);assertEquals(m.created,copy.created);
    }
    @Test public void blenderExportPreservesUnitsAndExcludesHiddenGeometry()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();fixture().exportZip(out);Map<String,String> entries=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry e;while((e=zip.getNextEntry())!=null)entries.put(e.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));}
        assertEquals(4,entries.size());String obj=entries.get("room.obj");assertEquals(4,obj.lines().filter(s->s.startsWith("v ")).count());assertEquals(2,obj.lines().filter(s->s.startsWith("f ")).count());assertTrue(obj.contains("f 1 2 3"));assertTrue(obj.contains("mtllib room.mtl"));assertTrue(entries.get("room.mtl").contains("newmtl surface_0"));
        assertEquals(2,RoomModel.fromJson(new JSONObject(entries.get("project.json"))).surfaces.size());
    }
    @Test public void rejectInvalidProjectSchema()throws Exception{
        JSONObject json=fixture().toJson();json.put("schemaVersion",2);try{RoomModel.fromJson(json);fail("Invalid schema accepted");}catch(JSONException expected){}
    }
    @Test public void coverageNeedsMotionFloorAndWalls(){assertFalse(RoomGeometry.ready(0,5,4));assertFalse(RoomGeometry.ready(1,2,4));assertFalse(RoomGeometry.ready(1,3,.4f));assertTrue(RoomGeometry.ready(1,3,1));}
}
