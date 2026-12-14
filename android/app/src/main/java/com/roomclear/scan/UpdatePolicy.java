package com.roomclear.scan;

import org.json.*;
import java.net.URI;
import java.security.MessageDigest;
import java.util.*;

/** Validate release metadata independently of Android's installer. */
public final class UpdatePolicy {
    public static final String MANIFEST_URL="https://raw.githubusercontent.com/Xinramen/room-scan-android/main/update.json";
    public static final long MAX_APK_BYTES=120L*1024*1024;
    public final long versionCode,sizeBytes;
    public final String versionName,apkUrl,sha256,notes;

    public UpdatePolicy(JSONObject data) throws Exception {
        if(data.getInt("schemaVersion")!=1)throw new IllegalArgumentException("Unsupported update format");
        if(!"com.roomclear.scan".equals(data.getString("packageName")))throw new IllegalArgumentException("Wrong app in update metadata");
        versionCode=data.getLong("versionCode");sizeBytes=data.getLong("sizeBytes");
        versionName=data.getString("versionName");apkUrl=data.getString("apkUrl");
        sha256=data.getString("sha256").toLowerCase(Locale.ROOT);notes=data.optString("notes","");
        if(versionCode<1||sizeBytes<1||sizeBytes>MAX_APK_BYTES||versionName.isEmpty()||versionName.length()>40||notes.length()>2000||!sha256.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid release metadata");
        URI uri=new URI(apkUrl);
        if(!"https".equals(uri.getScheme())||!"raw.githubusercontent.com".equals(uri.getHost())||uri.getPort()!=-1||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null||!uri.getRawPath().matches("/Xinramen/room-scan-android/main/[A-Za-z0-9._-]+\\.apk"))
            throw new IllegalArgumentException("Update must come from this app's GitHub repository");
    }
    public boolean isNewer(long installed){return versionCode>installed;}
    public void verifyDownload(long size,String hash){
        if(size!=sizeBytes||!MessageDigest.isEqual(sha256.getBytes(java.nio.charset.StandardCharsets.US_ASCII),hash.toLowerCase(Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
            throw new IllegalArgumentException("The update download is incomplete or damaged. Try again.");
    }
    public static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    public static boolean sameSigners(byte[][] installed,byte[][] candidate) throws Exception {
        if(installed==null||candidate==null||installed.length==0||candidate.length!=installed.length)return false;
        Set<String> a=new HashSet<>(),b=new HashSet<>();
        for(byte[] value:installed)a.add(hex(MessageDigest.getInstance("SHA-256").digest(value)));
        for(byte[] value:candidate)b.add(hex(MessageDigest.getInstance("SHA-256").digest(value)));
        return a.equals(b);
    }
}
