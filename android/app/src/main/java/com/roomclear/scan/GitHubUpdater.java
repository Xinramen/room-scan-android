package com.roomclear.scan;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** User-approved updates from a public GitHub repository, without a browser. */
public final class GitHubUpdater {
    private final Activity activity;
    private final BooleanSupplier canPrompt;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean busy,active,awaitingPermission;
    private volatile boolean closed,cancelled;
    private long lastAttempt;
    private AlertDialog offer;
    private ProgressDialog progress;
    private File pendingFile;
    private UpdatePolicy pendingRelease;

    public GitHubUpdater(Activity activity,BooleanSupplier canPrompt){this.activity=activity;this.canPrompt=canPrompt;}
    private void ui(Runnable action){activity.runOnUiThread(()->{if(!closed&&!activity.isFinishing())action.run();});}
    private void message(String text){Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
    public void resume(){
        active=true;
        if(awaitingPermission){awaitingPermission=false;if(activity.getPackageManager().canRequestPackageInstalls())installPending();else message("Update ready. Allow installation when you next choose Update.");}
    }
    public void pause(){active=false;}
    public void close(){closed=true;cancelled=true;worker.shutdownNow();if(offer!=null)offer.dismiss();if(progress!=null)progress.dismiss();}
    public void check(boolean manual){
        if(closed||busy||(offer!=null&&offer.isShowing()))return;
        long now=System.currentTimeMillis();
        long lastSuccess=activity.getPreferences(0).getLong("updateLastSuccess",0);
        if(!manual&&(now-lastAttempt<600_000||now-lastSuccess<3_600_000))return;
        lastAttempt=now;busy=true;if(manual)message("Checking for updates…");
        worker.execute(()->{
            try{
                UpdatePolicy release=new UpdatePolicy(new JSONObject(readManifest()));
                long installed=version(activity.getPackageManager().getPackageInfo(activity.getPackageName(),0));
                activity.getPreferences(0).edit().putLong("updateLastSuccess",System.currentTimeMillis()).apply();
                ui(()->{busy=false;if(!active||!canPrompt.getAsBoolean())return;
                    if(!release.isNewer(installed)){if(manual)message("You're up to date · "+release.versionName);return;}
                    offer=new AlertDialog.Builder(activity).setTitle("Update to "+release.versionName+"?")
                        .setMessage(release.notes+"\n\nThe app will download the update from GitHub. Android will ask you to confirm installation. Your saved rooms stay on this phone.")
                        .setPositiveButton("Update app",(d,w)->{if(pendingFile!=null&&pendingFile.isFile()&&pendingRelease!=null&&release.sha256.equals(pendingRelease.sha256))requestInstall();else download(release);}).setNegativeButton("Later",null).create();offer.show();
                });
            }catch(Exception e){ui(()->{busy=false;if(manual&&active)message("Could not check for updates. "+e.getMessage());});}
        });
    }
    private HttpURLConnection connect(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(15_000);c.setReadTimeout(30_000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("User-Agent","RoomScanAndroid");
        if(c.getResponseCode()!=200){int code=c.getResponseCode();c.disconnect();throw new IOException("GitHub returned HTTP "+code+". Check your connection and retry.");}return c;
    }
    private String readManifest()throws Exception{
        HttpURLConnection c=connect(UpdatePolicy.MANIFEST_URL);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] block=new byte[4096];int count;while((count=in.read(block))!=-1){if(closed||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");if(out.size()+count>65536)throw new IOException("Update metadata is too large");out.write(block,0,count);}return out.toString("UTF-8");
        }finally{c.disconnect();}
    }
    private void download(UpdatePolicy release){
        if(busy||closed)return;busy=true;cancelled=false;
        progress=new ProgressDialog(activity);progress.setTitle("Updating Room Scan");progress.setMessage("Downloading and verifying the update…");progress.setCancelable(false);progress.setButton(DialogInterface.BUTTON_NEGATIVE,"Cancel",(d,w)->cancelled=true);progress.show();
        worker.execute(()->{
            File temp=null;
            try{
                File dir=new File(activity.getCacheDir(),"updates");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create update folder");
                temp=new File(dir,release.sha256+".part.apk");File ready=new File(dir,release.sha256+".apk");
                HttpURLConnection c=connect(release.apkUrl);MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0,start=System.currentTimeMillis();
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){
                    byte[] block=new byte[16384];int count;
                    while((count=in.read(block))!=-1){if(closed||cancelled||Thread.currentThread().isInterrupted())throw new IOException("Update cancelled");if(System.currentTimeMillis()-start>180_000)throw new IOException("Download timed out. Try again.");total+=count;if(total>release.sizeBytes)throw new IOException("Unexpected update size");digest.update(block,0,count);out.write(block,0,count);}
                }finally{c.disconnect();}
                if(closed||cancelled)throw new IOException("Update cancelled");
                release.verifyDownload(total,UpdatePolicy.hex(digest.digest()));verifyPackage(temp,release);
                java.nio.file.Files.move(temp.toPath(),ready.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);temp=null;
                ui(()->{busy=false;progress.dismiss();pendingFile=ready;pendingRelease=release;if(active&&canPrompt.getAsBoolean())requestInstall();else message("Update downloaded. Return Home and choose Check for updates to continue.");});
            }catch(Exception e){ui(()->{busy=false;progress.dismiss();if(active)message("Update not installed. "+e.getMessage());});}
            finally{if(temp!=null)temp.delete();}
        });
    }
    private static long version(PackageInfo info){return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}
    private static byte[][] certificates(PackageInfo info){
        Signature[] signatures=Build.VERSION.SDK_INT>=28?(info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()):info.signatures;
        if(signatures==null)return null;byte[][] result=new byte[signatures.length][];for(int i=0;i<result.length;i++)result[i]=signatures[i].toByteArray();return result;
    }
    private void verifyPackage(File file,UpdatePolicy release)throws Exception{
        PackageManager pm=activity.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=pm.getPackageInfo(activity.getPackageName(),flags),candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(candidate==null||!activity.getPackageName().equals(candidate.packageName)||version(candidate)!=release.versionCode||version(candidate)<=version(installed)||!UpdatePolicy.sameSigners(certificates(installed),certificates(candidate)))throw new IOException("The update's app identity, version or signing key does not match this installation.");
    }
    private void requestInstall(){
        if(!activity.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(activity).setTitle("Allow Room Scan updates")
                .setMessage("Android needs your permission for Room Scan to install its updates. Enable Allow from this source on the next screen, then return here. You can revoke this permission in Android Settings.")
                .setPositiveButton("Open Android Settings",(d,w)->{try{awaitingPermission=true;activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}catch(Exception e){awaitingPermission=false;message("Could not open installation settings.");}})
                .setNegativeButton("Later",null).show();return;
        }installPending();
    }
    private void installPending(){
        if(pendingFile==null||pendingRelease==null)return;
        try{
            verifyPackage(pendingFile,pendingRelease);
            Uri uri=Uri.parse("content://"+activity.getPackageName()+".updates/"+pendingFile.getName());
            Intent intent=new Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.setClipData(ClipData.newRawUri("Room Scan update",uri));activity.startActivity(intent);
        }catch(Exception e){message("Could not open installer. "+e.getMessage());}
    }
}
