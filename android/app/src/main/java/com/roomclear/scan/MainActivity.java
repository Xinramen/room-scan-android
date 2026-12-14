package com.roomclear.scan;

import android.Manifest;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;
import com.google.ar.core.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

public final class MainActivity extends Activity {
    private LinearLayout root,body;
    private TextView status,selection;
    private Button finish;
    private Session session;
    private ScanView scan;
    private RoomModel captured,model,exportSnapshot;
    private EditorView editor;
    private GitHubUpdater updates;
    private boolean fourPhotoMode;
    private final List<FourPhotoRoom.Shot> photos=new ArrayList<>();
    private FrameLayout photoFrame;
    private TextView photoStep,markPrompt;
    private Button takePhoto,usePhoto,retakePhoto,undoMark;
    private CornerPhotoView annotation;
    private Bitmap pendingPhoto;
    private FourPhotoRoom.Shot pendingShot;
    private long captureCreated;
    private boolean photoBusy;
    private boolean installRequested,scanning,requestingStart;
    private final Deque<RoomModel> undo=new ArrayDeque<>();
    private final int green=Color.rgb(94,234,212),ink=Color.rgb(17,24,39);
    @Override public void onCreate(Bundle state){super.onCreate(state);updates=new GitHubUpdater(this,()->!scanning&&!requestingStart&&editor==null);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);home();}
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(6),0,dp(6));return t;}
    private Button button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(ink);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));b.setOnClickListener(v->action.run());return b;}
    private void shell(String title,String subtitle){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(ink);root.setPadding(dp(18),dp(14),dp(18),dp(14));
        root.setOnApplyWindowInsetsListener((v,insets)->{int top,bottom;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars());top=bars.top;bottom=bars.bottom;}else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}v.setPadding(dp(18),top+dp(12),dp(18),bottom+dp(12));return insets;});
        root.addView(text("ROOM CLEAR / SCAN",12,green));root.addView(text(title,28,Color.WHITE));root.addView(text(subtitle,14,0xffb4c1d5));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);root.requestApplyInsets();
    }
    private File projectFile(RoomModel m){return new File(getFilesDir(),"room-"+m.created+".json");}
    private void home(){
        stopScan();editor=null;shell("Your room, in 3D","Scan with your phone. No measurements or markers.");
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);body.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        list.addView(text("Build from four guided photos",24,Color.WHITE));list.addView(text("For a four-wall room: photograph two opposite walls from two positions each, then mark their visible floor and ceiling corners. No surface detection or measurement entry.",16,0xffcbd5e1));
        list.addView(button("Four-photo room · start here",this::photoGuide));
        list.addView(button("Experimental automatic surface scan",()->{fourPhotoMode=false;requestingStart=true;startScan();}));
        list.addView(button("Check for updates · "+appVersion(),()->updates.check(true)));
        list.addView(text("Updates come directly from GitHub. Android asks you to approve installation; you do not need to download files in a browser.",13,0xff94a3b8));
        list.addView(text("Scans and edits stay on this phone. The app has no upload service. AR tracking uses Google's Play Services for AR, whose data processing is covered by Google's privacy policy.",13,0xff94a3b8));
        Button privacy=button("Google AR privacy information",()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://support.google.com/ar?p=how-google-play-services-for-ar-handles-your-data"))));list.addView(privacy);
        list.addView(button("Google Privacy Policy",()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://policies.google.com/privacy")))));
        list.addView(text("Saved spaces",20,Color.WHITE));
        File[] files=getFilesDir().listFiles((dir,name)->name.startsWith("room-")&&name.endsWith(".json"));
        if(files==null||files.length==0)list.addView(text("Your saved scans will appear here.",14,0xff94a3b8));
        else {Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));for(File file:files)list.addView(button("Open · "+android.text.format.DateFormat.format("MMM d, h:mm a",file.lastModified()),()->{try{model=RoomModel.fromJson(new JSONObject(new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8)));undo.clear();showEditor();}catch(Exception e){message("Could not open project: "+e.getMessage());}}));}
    }
    private String appVersion(){try{return "v"+getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "installed version";}}
    private void startScan(){
        if(session!=null||!requestingStart)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            if(shouldShowRequestPermissionRationale(Manifest.permission.CAMERA))new AlertDialog.Builder(this).setMessage("Camera access is needed to scan room surfaces. Images are not uploaded by this app.").setPositiveButton("Allow camera",(d,w)->requestPermissions(new String[]{Manifest.permission.CAMERA},10)).setNegativeButton("Cancel",(d,w)->requestingStart=false).show();
            else requestPermissions(new String[]{Manifest.permission.CAMERA},10);return;
        }
        ArCoreApk.Availability availability=ArCoreApk.getInstance().checkAvailability(this);
        if(availability.isTransient()){new Handler(Looper.getMainLooper()).postDelayed(this::startScan,500);return;}
        if(!availability.isSupported()){requestingStart=false;new AlertDialog.Builder(this).setTitle("AR tracking unavailable").setMessage("Scanning needs an ARCore-compatible Android phone with Google Play Services for AR. You can still open saved spaces.").setPositiveButton("OK",null).show();return;}
        try{
            if(ArCoreApk.getInstance().requestInstall(this,!installRequested)==ArCoreApk.InstallStatus.INSTALL_REQUESTED){installRequested=true;return;}
            session=new Session(this);Config config=new Config(session);config.setPlaneFindingMode(fourPhotoMode?Config.PlaneFindingMode.DISABLED:Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);config.setFocusMode(Config.FocusMode.AUTO);session.configure(config);session.resume();
            requestingStart=false;captured=null;scanning=true;if(fourPhotoMode){setupFourPhotos();return;}shell("Discover your space","Move slowly around the perimeter. Include floor, walls and corners.");
            status=text("Finding a stable camera position…",14,green);body.addView(status);
            scan=new ScanView(this,session,new ScanView.Listener(){
                @Override public void update(RoomModel value,String guidance,boolean ready){if(!scanning)return;if(value!=null)captured=value;status.setText(guidance);finish.setEnabled(ready);}
                @Override public void error(String detail){if(!scanning)return;status.setText(detail);finish.setEnabled(false);}
            });
            body.addView(scan,new LinearLayout.LayoutParams(-1,0,1));
            finish=button("Finish scan & edit",()->finishScan(false));finish.setEnabled(false);body.addView(finish);
            body.addView(button("Review partial scan",()->{if(captured==null||captured.surfaces.isEmpty()){message("No surfaces yet. Aim at a textured wall or floor and move sideways.");return;}new AlertDialog.Builder(this).setTitle("Open an incomplete scan?").setMessage("Only detected surfaces will be included. Missing areas will remain open.").setPositiveButton("Edit partial scan",(d,w)->finishScan(true)).setNegativeButton("Keep scanning",null).show();}));
            body.addView(button("Cancel scan",this::home));scan.onResume();
        }catch(Exception e){stopScan();requestingStart=false;message("Could not start AR: "+e.getClass().getSimpleName()+". Check AR services and retry.");}
    }
    private void photoGuide(){
        String guide="Use one room with FOUR walls, a flat floor and a flat ceiling.\n\nTurn on lights, clean the lens and keep furniture still. Stand a step inside each corner and hold the phone upright at chest/eye level. No height entry is needed. Keep this app open while walking.\n\n1. Near your first corner, aim across at the opposite wall. Include BOTH floor corners and BOTH ceiling corners of that wall. Capture.\n\n2. Move along your STARTING wall to its other corner. Aim at the SAME opposite wall as photo 1 and capture the same four junctions.\n\n3. Continue around the room to the next corner. Turn toward the wall you originally stood beside. Capture all four of its floor/ceiling junctions.\n\n4. Move to the final corner. Aim at the SAME starting wall as photo 3 and capture its same junctions.\n\nAfter each photo, tap: floor-left, floor-right, ceiling-right, ceiling-left. The outline must trace the target wall. Step back or retake if corners are out of frame. Do not guess junctions hidden by furniture.\n\nKeep the camera open between positions. Move sideways to initialize tracking, then hold still for each photo. This produces an estimated six-surface room shell, not survey-grade CAD. L-shaped rooms and sloping ceilings need a different capture method.";
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xfff1f5f9);TextView content=text(guide,16,0xff111827);content.setPadding(dp(22),dp(12),dp(22),dp(12));scroll.addView(content);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("How to take the four photos").setView(scroll).setNegativeButton("Close",null);
        if(!scanning)dialog.setPositiveButton("Start guided capture",(d,w)->{fourPhotoMode=true;requestingStart=true;startScan();});dialog.show();
    }
    private void setupFourPhotos(){
        photos.clear();photoBusy=false;captureCreated=System.currentTimeMillis();shell("Four-photo room","Keep the camera open while walking between positions.");
        photoStep=text(FourPhotoRoom.STEPS[0],15,Color.WHITE);body.addView(photoStep);
        status=text("Initializing motion tracking…",13,green);body.addView(status);
        photoFrame=new FrameLayout(this);body.addView(photoFrame,new LinearLayout.LayoutParams(-1,0,1));
        scan=new ScanView(this,session,new ScanView.Listener(){
            @Override public void update(RoomModel value,String guidance,boolean ready){if(!scanning||!fourPhotoMode||annotation!=null||photoBusy)return;status.setText(ready?"Tracking ready · hold still for your photo":"Tracking paused · aim at textured edges and move slowly");takePhoto.setEnabled(ready&&photos.size()<4);}
            @Override public void error(String detail){if(scanning){status.setText(detail);takePhoto.setEnabled(false);}}
        });scan.setPhotoMode();photoFrame.addView(scan,new FrameLayout.LayoutParams(-1,-1));
        markPrompt=text("Include the entire target wall: floor to ceiling, left to right.",14,green);body.addView(markPrompt);
        takePhoto=button("Capture photo 1",this::captureFourPhoto);takePhoto.setEnabled(false);body.addView(takePhoto);
        LinearLayout marks=new LinearLayout(this);undoMark=button("Undo mark",()->{if(annotation!=null)annotation.undo();});retakePhoto=button("Retake",this::retakeFourPhoto);usePhoto=button("Use photo",this::acceptFourPhoto);
        marks.addView(undoMark,new LinearLayout.LayoutParams(0,-2,1));marks.addView(retakePhoto,new LinearLayout.LayoutParams(0,-2,1));marks.addView(usePhoto,new LinearLayout.LayoutParams(0,-2,1));body.addView(marks);undoMark.setEnabled(false);usePhoto.setEnabled(false);
        LinearLayout navigation=new LinearLayout(this);navigation.addView(button("Instructions",this::photoGuide),new LinearLayout.LayoutParams(0,-2,1));navigation.addView(button("Cancel",this::home),new LinearLayout.LayoutParams(0,-2,1));body.addView(navigation);scan.onResume();
    }
    private void captureFourPhoto(){
        if(photos.size()>=4||annotation!=null||photoBusy)return;photoBusy=true;takePhoto.setEnabled(false);status.setText("Capturing… hold still.");
        scan.takePhoto(new ScanView.PhotoListener(){
            @Override public void failure(String problem){photoBusy=false;if(scanning){status.setText(problem);}}
            @Override public void photo(Bitmap image,FourPhotoRoom.Shot raw){
                photoBusy=false;if(!scanning||!fourPhotoMode){image.recycle();return;}pendingPhoto=image;pendingShot=new FourPhotoRoom.Shot("view-"+(photos.size()+1)+".jpg",raw.width,raw.height,raw.timestamp,raw.origin,raw.inverseVP);
                annotation=new CornerPhotoView(MainActivity.this,image,pendingShot,()->refreshMarks());photoFrame.addView(annotation,new FrameLayout.LayoutParams(-1,-1));takePhoto.setEnabled(false);status.setText("Mark the FOUR junctions of the target wall.");refreshMarks();
            }
        });
    }
    private void refreshMarks(){int count=pendingShot==null?0:pendingShot.taps.size();markPrompt.setText(count<4?"Tap "+(count+1)+"/4: "+FourPhotoRoom.LABELS[count]:"Check the outline follows the wall, then tap Use photo.");undoMark.setEnabled(count>0);usePhoto.setEnabled(count==4);}
    private void discardAnnotation(){if(annotation!=null){photoFrame.removeView(annotation);annotation=null;}if(pendingPhoto!=null){pendingPhoto.recycle();pendingPhoto=null;}pendingShot=null;}
    private void retakeFourPhoto(){
        if(photoBusy)return;
        if(annotation!=null)discardAnnotation();else if(!photos.isEmpty())photos.remove(photos.size()-1);
        usePhoto.setEnabled(false);undoMark.setEnabled(false);photoStep.setText(FourPhotoRoom.STEPS[Math.min(photos.size(),3)]);takePhoto.setText("Capture photo "+(photos.size()+1));markPrompt.setText("Fit both floor corners and both ceiling corners of the target wall.");status.setText("Wait for tracking, then hold still and capture.");
    }
    private void acceptFourPhoto(){
        if(pendingShot==null||pendingShot.taps.size()!=4)return;
        try{
            File folder=new File(getFilesDir(),"capture-"+captureCreated);if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Could not save photos");
            try(OutputStream out=new FileOutputStream(new File(folder,pendingShot.image))){if(!pendingPhoto.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException("Photo encoding failed");}
            photos.add(pendingShot);discardAnnotation();usePhoto.setEnabled(false);undoMark.setEnabled(false);
            if(photos.size()==4){
                takePhoto.setEnabled(false);markPrompt.setText("Building a room from matched corner rays…");
                try{model=FourPhotoRoom.build(photos,captureCreated);undo.clear();stopScan();showEditor();save(false);}
                catch(Exception e){markPrompt.setText(e.getMessage());photoStep.setText("The four photos did not agree. Retake previous photos, or cancel and start again. No substitute room was generated.");}
            }else{photoStep.setText(FourPhotoRoom.STEPS[photos.size()]);takePhoto.setText("Capture photo "+(photos.size()+1));markPrompt.setText("Keep the app open and move to the next position.");}
        }catch(Exception e){message("Photo could not be saved: "+e.getMessage());}
    }
    private void finishScan(boolean partial){if(captured==null||captured.surfaces.isEmpty())return;model=captured.copy();model.partial=partial;undo.clear();stopScan();showEditor();save(false);}
    private void stopScan(){scanning=false;requestingStart=false;if(scan!=null){scan.onPause();scan=null;}if(annotation!=null)discardAnnotation();if(session!=null){try{session.pause();}catch(Exception ignored){}Session old=session;session=null;new Thread(old::close,"close-ar-session").start();}}
    private void showEditor(){
        shell("Make it yours",model.capture!=null?"Four-photo estimated shell · inspect every corner":model.partial?"Partial scan · detected surfaces only":"Coverage target reached · check surfaces for gaps");
        selection=text("Tap a surface to edit it",14,green);body.addView(selection);
        editor=new EditorView(this,model,index->selection.setText(index<0?"Tap a surface to edit it":model.surfaces.get(index).kind+" · "+model.surfaces.get(index).id));body.addView(editor,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=new LinearLayout(this);row.addView(button("Colour",this::colour),new LinearLayout.LayoutParams(0,-2,1));row.addView(button("Move",this::move),new LinearLayout.LayoutParams(0,-2,1));row.addView(button("Hide",()->edit(s->s.hidden=true)),new LinearLayout.LayoutParams(0,-2,1));body.addView(row);
        LinearLayout other=new LinearLayout(this);other.addView(button("Surfaces",this::surfaceList),new LinearLayout.LayoutParams(0,-2,1));other.addView(button("Undo",()->{if(undo.isEmpty()){message("No changes to undo");return;}model=undo.pop();editor.model=model;editor.selected=-1;selection.setText("Change undone");editor.invalidate();}),new LinearLayout.LayoutParams(0,-2,1));other.addView(button("Fit view",()->editor.resetCamera()),new LinearLayout.LayoutParams(0,-2,1));body.addView(other);
        LinearLayout file=new LinearLayout(this);file.addView(button("Save",()->save(true)),new LinearLayout.LayoutParams(0,-2,1));file.addView(button("Export",this::export),new LinearLayout.LayoutParams(0,-2,1));file.addView(button("Home",()->{save(false);home();}),new LinearLayout.LayoutParams(0,-2,1));body.addView(file);
    }
    private interface Change {void apply(RoomModel.Surface surface);}
    private void remember(){undo.push(model.copy());while(undo.size()>30)undo.removeLast();}
    private void edit(Change change){if(editor==null||editor.selected<0){message("Select a surface first");return;}remember();change.apply(model.surfaces.get(editor.selected));editor.invalidate();}
    private void colour(){if(editor.selected<0){message("Select a surface first");return;}String[] names={"Chalk","Sand","Slate","Sage","Clay","Ocean"};int[] colors={0xffe2e8f0,0xffcbb995,0xff64748b,0xff8eaa94,0xffb97d69,0xff5b91ad};new AlertDialog.Builder(this).setTitle("Surface colour").setItems(names,(d,index)->edit(s->s.color=colors[index])).show();}
    private void move(){if(editor.selected<0){message("Select a surface first");return;}new AlertDialog.Builder(this).setTitle("Move surface").setItems(new String[]{"Outward","Inward"},(d,index)->edit(s->{float[] normal=RoomGeometry.normal(s.vertices);float step=index==0?.05f:-.05f;for(int i=0;i<s.vertices.length;i++)s.vertices[i]+=normal[i%3]*step;})).show();}
    private void surfaceList(){String[] labels=new String[model.surfaces.size()];for(int i=0;i<labels.length;i++){RoomModel.Surface s=model.surfaces.get(i);labels[i]=(s.hidden?"Hidden · ":"")+s.kind+" · "+s.id;}new AlertDialog.Builder(this).setTitle("Select or restore surface").setItems(labels,(d,index)->{editor.selected=index;RoomModel.Surface s=model.surfaces.get(index);if(s.hidden){remember();s.hidden=false;}selection.setText(s.kind+" · "+s.id);editor.invalidate();}).show();}
    private void save(boolean announce){try{android.util.AtomicFile file=new android.util.AtomicFile(projectFile(model));FileOutputStream output=file.startWrite();try{output.write(model.toJson().toString(2).getBytes(StandardCharsets.UTF_8));file.finishWrite(output);}catch(Exception e){file.failWrite(output);throw e;}if(announce)message("Space saved on this phone");}catch(Exception e){message("Save failed: "+e.getMessage());}}
    private void export(){exportSnapshot=model.copy();Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/zip");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"room-scan-"+model.created+".zip");startActivityForResult(intent,20);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==20&&result==RESULT_OK&&data!=null&&data.getData()!=null&&exportSnapshot!=null){RoomModel snapshot=exportSnapshot;android.net.Uri uri=data.getData();new Thread(()->{try{OutputStream output=getContentResolver().openOutputStream(uri);if(output==null)throw new IOException("No output stream");snapshot.exportZip(output,getFilesDir());runOnUiThread(()->message("Exported OBJ, materials, project and available capture photos"));}catch(Exception e){runOnUiThread(()->message("Export failed: "+e.getMessage()));}},"export-room").start();}}
    private void message(String value){Toast.makeText(this,value,Toast.LENGTH_LONG).show();}
    @Override protected void onPause(){updates.pause();if(editor!=null&&model!=null)save(false);if(scan!=null)scan.onPause();if(session!=null)try{session.pause();}catch(Exception ignored){}super.onPause();}
    @Override protected void onResume(){super.onResume();updates.resume();if(session!=null){try{session.resume();if(scan!=null)scan.onResume();}catch(Exception e){message("Camera unavailable. Return home and retry.");}}else if(requestingStart)startScan();else if(editor==null)updates.check(false);}
    @Override protected void onDestroy(){updates.close();stopScan();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==10){if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)startScan();else{requestingStart=false;new AlertDialog.Builder(this).setTitle("Camera permission needed").setMessage("Enable camera access in Android Settings to scan. Saved projects remain available.").setPositiveButton("Settings",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())))).setNegativeButton("Cancel",null).show();}}}
    @Override public void onBackPressed(){if(scanning){new AlertDialog.Builder(this).setMessage("Discard this scan?").setPositiveButton("Discard",(d,w)->home()).setNegativeButton("Keep scanning",null).show();}else if(editor!=null){save(false);home();}else super.onBackPressed();}
}
