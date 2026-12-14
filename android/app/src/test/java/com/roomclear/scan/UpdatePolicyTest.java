package com.roomclear.scan;

import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;

public class UpdatePolicyTest {
    private JSONObject fixture()throws Exception{
        return new JSONObject().put("schemaVersion",1).put("packageName","com.roomclear.scan")
            .put("versionCode",3).put("versionName","0.3.0").put("sizeBytes",1024)
            .put("sha256","a".repeat(64)).put("apkUrl","https://raw.githubusercontent.com/Xinramen/room-scan-android/main/room-scan-0.3.0-debug.apk");
    }
    private void reject(JSONObject data)throws Exception{try{new UpdatePolicy(data);fail("Invalid release accepted");}catch(IllegalArgumentException expected){}}
    @Test public void onlyOfferStrictlyNewerVersions()throws Exception{UpdatePolicy p=new UpdatePolicy(fixture());assertTrue(p.isNewer(2));assertFalse(p.isNewer(3));assertFalse(p.isNewer(4));}
    @Test public void rejectExternalOrAmbiguousDownloadLocations()throws Exception{
        for(String url:new String[]{"http://raw.githubusercontent.com/Xinramen/room-scan-android/main/app.apk","https://example.com/app.apk","https://raw.githubusercontent.com/other/repo/main/app.apk","https://raw.githubusercontent.com/Xinramen/room-scan-android/main/../app.apk","https://raw.githubusercontent.com/Xinramen/room-scan-android/main/app.apk?token=x","https://user@raw.githubusercontent.com/Xinramen/room-scan-android/main/app.apk"})reject(fixture().put("apkUrl",url));
    }
    @Test public void rejectWrongPackageMissingHashOrOversizedApk()throws Exception{
        reject(fixture().put("packageName","other.app"));reject(fixture().put("sha256","bad"));reject(fixture().put("sizeBytes",UpdatePolicy.MAX_APK_BYTES+1));reject(fixture().put("versionCode",0));
    }
    @Test public void requireCompleteDownloadAndExactHash()throws Exception{
        UpdatePolicy p=new UpdatePolicy(fixture());p.verifyDownload(1024,"A".repeat(64));
        try{p.verifyDownload(1023,"a".repeat(64));fail();}catch(IllegalArgumentException expected){}
        try{p.verifyDownload(1024,"b".repeat(64));fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void requireSameSigningIdentity()throws Exception{
        assertTrue(UpdatePolicy.sameSigners(new byte[][]{{1,2},{3,4}},new byte[][]{{3,4},{1,2}}));
        assertFalse(UpdatePolicy.sameSigners(new byte[][]{{1,2}},new byte[][]{{5,6}}));
        assertFalse(UpdatePolicy.sameSigners(new byte[][]{{1,2}},new byte[][]{}));
        assertFalse(UpdatePolicy.sameSigners(null,new byte[][]{{1,2}}));
    }
}
