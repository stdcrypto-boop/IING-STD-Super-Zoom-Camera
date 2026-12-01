package id.std.superzoom;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.ContentValues;
import android.os.Bundle;
import android.provider.MediaStore;
import android.graphics.*;
import android.widget.*;
import android.view.*;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.video.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.os.PowerManager;
import android.util.Size;
import androidx.camera.camera2.interop.*;
import androidx.camera.core.resolutionselector.*;

@ExperimentalCamera2Interop
public class MainActivity extends ComponentActivity {
 private volatile String captureDiagnostics="";
 private volatile int sessionGeneration;
 private final java.util.Map<Float,Button> presets=new java.util.LinkedHashMap<>();
 private CameraSelector selector=CameraSelector.DEFAULT_BACK_CAMERA;
 private String stabilization="Otomatis";
 private ProcessCameraProvider cameraProvider;
 VideoCapture<Recorder> video; Recording recording; Button recordButton; boolean videoMode=false; PreviewView view; androidx.camera.core.Camera camera; ImageCapture capture; TextView label; TextView resolutionLabel; boolean highResolution=false; SeekBar slider; float zoom=1, minZoom=1, maxZoom=1; float appliedNative=1f; final android.os.Handler zoomHandler=new android.os.Handler(android.os.Looper.getMainLooper()); boolean zoomQueued=false; final Runnable zoomTask=()->{zoomQueued=false;apply(zoom);}; boolean busy=false, settling=false, focusing=false; boolean focusLocked=false; int focusGeneration=0; int zoomGeneration=0; int mode=0; boolean torch=false; boolean starting=false; Button shot; Button focusButton; 
 @Override public void onCreate(Bundle b){super.onCreate(b);
 LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xff101010);
 label=new TextView(this);label.setTextColor(0xffffcf70);label.setTextSize(22);label.setGravity(17);label.setText("SUPER ZOOM • 1x");label.setContentDescription("Rasio zoom kamera");root.addView(label); resolutionLabel=new TextView(this);resolutionLabel.setTextColor(0xffcccccc);resolutionLabel.setGravity(17);resolutionLabel.setText("Memeriksa resolusi kamera");root.addView(resolutionLabel);Button res=new Button(this);res.setText("RESOLUSI FOTO");LinearLayout settings=new LinearLayout(this);settings.setOrientation(1);settings.addView(res);res.setOnLongClickListener(v->{showCameraCapabilities();return true;});res.setOnClickListener(v->{if(busy||starting||videoMode)return;String[] names={"Standar (sekitar 12 MP)","Maksimum tersedia"};int[] targets={12,0};new android.app.AlertDialog.Builder(this).setTitle("Target resolusi asli").setItems(names,(d,i)->{highResolution=targets[i]==0;res.setText("RESOLUSI: "+names[i]);start();}).show();});
 FrameLayout frame=new FrameLayout(this);frame.setClipChildren(true);view=new PreviewView(this);view.setImplementationMode(PreviewView.ImplementationMode.PERFORMANCE);view.setScaleType(PreviewView.ScaleType.FIT_CENTER);view.setKeepScreenOn(true);frame.addView(view,new FrameLayout.LayoutParams(-1,-1));View cross=new View(this){final Paint reticlePaint=new Paint(3);{reticlePaint.setColor(0xaaffcf70);reticlePaint.setStrokeWidth(2);}@Override protected void onDraw(Canvas canvas){Paint p=reticlePaint;float x=getWidth()/2f,y=getHeight()/2f;canvas.drawLine(x-22,y,x-7,y,p);canvas.drawLine(x+7,y,x+22,y,p);canvas.drawLine(x,y-22,x,y-7,p);canvas.drawLine(x,y+7,x,y+22,p);}};frame.addView(cross,new FrameLayout.LayoutParams(-1,-1));root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
 slider=new SeekBar(this);slider.setMax(ZoomPolicy.STEPS);root.addView(slider);slider.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));slider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));
 slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int progress,boolean user){
     if(user)queueZoom(ZoomPolicy.ratio(progress,minZoom,ZoomPolicy.DISPLAY_MAX));
   }
   public void onStartTrackingTouch(SeekBar bar){}
   public void onStopTrackingTouch(SeekBar bar){flushZoom();}
 });
 HorizontalScrollView scroll=new HorizontalScrollView(this);
 LinearLayout buttons=new LinearLayout(this);
 for(float preset:new float[]{1,2,3,5,8,10,15,20,30,50}){
   Button button=new Button(this);
   button.setText(Integer.toString((int)preset)+"×");
   button.setOnClickListener(v->{queueZoom(preset);flushZoom();});
   buttons.addView(button);
   presets.put(preset,button);
 }
 scroll.addView(buttons); root.addView(scroll);

 TextView hint=new TextView(this);hint.setText("Zoom Camera2 berlaku pada foto dan video. Zoom digital tambahan hanya untuk membidik di preview.");settings.addView(hint);
 Button lenses=new Button(this);lenses.setText("PILIH KAMERA");
 lenses.setOnClickListener(v->chooseCamera());settings.addView(lenses);
 LinearLayout modes=new LinearLayout(this); String[] names={"Normal","Siang","Malam","Bulan"}; for(int i=0;i<names.length;i++){final int selected=i;Button m=new Button(this);m.setText(names[i]);m.setTextSize(11);modes.addView(m,new LinearLayout.LayoutParams(0,-2,1));m.setOnClickListener(v->{if(!busy&&!starting&&recording==null){mode=selected;toast("Mode "+names[selected]);exposure();}});}settings.addView(modes); Button steady=new Button(this);steady.setText("STABILISASI HARDWARE OTOMATIS");settings.addView(steady);steady.setOnClickListener(v->showCameraCapabilities()); Button lock=new Button(this);focusButton=lock;lock.setText("KUNCI FOKUS JAUH");settings.addView(lock); Button infinity=new Button(this);infinityButton=infinity;infinity.setText("FOKUS INFINITY");settings.addView(infinity);infinity.setOnClickListener(v->infinityFocus(infinity));lock.setOnClickListener(v->{if(camera==null||busy||starting||settling||infinityActive)return;focusLocked=!focusLocked;lock.setText(focusLocked?"BUKA KUNCI FOKUS":"KUNCI FOKUS JAUH");if(focusLocked)focusAt(view.getWidth()/2f,view.getHeight()/2f);else{focusGeneration++;focusing=false;camera.getCameraControl().cancelFocusAndMetering();shot.setEnabled(!settling&&!busy);}}); Button light=new Button(this);light.setText("Lampu");settings.addView(light); Button locate=new Button(this);locate.setText("TAHAN UNTUK CARI OBJEK");settings.addView(locate);locate.setOnTouchListener(new View.OnTouchListener(){float saved=1;public boolean onTouch(View v,MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN){if(busy||starting||settling||recording!=null)return false;saved=zoom;queueZoom(1);flushZoom();return true;}if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){queueZoom(saved);flushZoom();return true;}return true;}});light.setOnClickListener(v->{if(camera!=null&&camera.getCameraInfo().hasFlashUnit()){torch=!torch;camera.getCameraControl().enableTorch(torch);light.setText(torch?"Lampu ON":"Lampu OFF");}else toast("Lampu tidak tersedia");});
 shot=new Button(this);shot.setEnabled(false);shot.setText("● AMBIL FOTO");shot.setTextColor(0xff302000);shot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));Button settingsButton=new Button(this);settingsButton.setText("⚙ PENGATURAN KAMERA");root.addView(settingsButton);settingsButton.setOnClickListener(v->{android.widget.ScrollView panel=new android.widget.ScrollView(this);if(settings.getParent()!=null)((android.view.ViewGroup)settings.getParent()).removeView(settings);panel.addView(settings);android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Kontrol kamera").setView(panel).setPositiveButton("Selesai",null).create();dialog.setOnDismissListener(d->panel.removeView(settings));dialog.show();});root.addView(shot);recordButton=new Button(this);recordButton.setText("MODE VIDEO");root.addView(recordButton);recordButton.setOnClickListener(v->toggleVideo());shot.setOnClickListener(v->shoot());
 final ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   @Override public boolean onScaleBegin(ScaleGestureDetector d){return camera!=null&&!busy&&!starting;}
   @Override public boolean onScale(ScaleGestureDetector d){
     queueZoom(zoom*d.getScaleFactor());
     return true;
   }
   @Override public void onScaleEnd(ScaleGestureDetector d){flushZoom();}
 });
 cross.setOnTouchListener(new View.OnTouchListener(){boolean multi;float downX,downY;public boolean onTouch(View v,MotionEvent e){int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){multi=false;downX=e.getX();downY=e.getY();}if(e.getPointerCount()>1)multi=true;pinch.onTouchEvent(e);if(action==MotionEvent.ACTION_UP&&!multi&&camera!=null&&!busy&&!focusLocked&&!starting&&Math.hypot(e.getX()-downX,e.getY()-downY)<ViewConfiguration.get(MainActivity.this).getScaledTouchSlop()){focusAt(ZoomPolicy.sourceCoordinate(e.getX(),view.getWidth(),view.getScaleX()),ZoomPolicy.sourceCoordinate(e.getY(),view.getHeight(),view.getScaleY()));}return true;}});

 setContentView(root);if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)view.post(this::start);else requestPermissions(new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO},1);
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r!=1)return;if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)view.post(this::start);else toast("Izin kamera diperlukan");}
 void start(){
   if(starting||isDestroyed()||busy||recording!=null)return;
   starting=true;
   shot.setEnabled(false);recordButton.setEnabled(false);slider.setEnabled(false);
   zoomHandler.removeCallbacks(zoomTask);zoomQueued=false;zoomGeneration++;settling=false;
   focusGeneration++;focusing=false;focusLocked=false;infinityActive=false;
   focusButton.setText("KUNCI FOKUS JAUH");infinityButton.setText("FOKUS INFINITY");
   var instance=ProcessCameraProvider.getInstance(this);
   instance.addListener(()->{
     if(isDestroyed())return;
     try{
       cameraProvider=instance.get();
       try{bindCamera(false);}
       catch(IllegalArgumentException|IllegalStateException incompatible){bindCamera(true);}
     }catch(Exception failure){
       camera=null;
       resolutionLabel.setText("Kamera belum siap");
       toast("Kamera gagal dibuka: "+failure.getMessage());
     }finally{
       starting=false;
       refreshControls();
     }
     if(camera!=null){apply(zoom);exposure();}
   },ContextCompat.getMainExecutor(this));
 }

 private void bindCamera(boolean fallback){
   int session=++sessionGeneration;
   captureDiagnostics="";
   cameraProvider.unbindAll();
   camera=null;torch=false;
   Camera2CameraInfo info=Camera2CameraInfo.from(cameraProvider.getCameraInfo(selector));
   AspectRatioStrategy aspect=videoMode?AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY:
       AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY;
   Preview.Builder previewBuilder=new Preview.Builder();
   if(!fallback){
     boolean warm=thermalStatus()>=PowerManager.THERMAL_STATUS_MODERATE;
     Size target=videoMode?new Size(1920,1080):warm?new Size(1440,1080):new Size(1920,1440);
     previewBuilder.setResolutionSelector(new ResolutionSelector.Builder()
         .setAspectRatioStrategy(aspect)
         .setResolutionStrategy(new ResolutionStrategy(target,ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
         .build());
   }
   int[] eis=info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES);
   int[] ois=info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
   Camera2Interop.Extender<Preview> interop=new Camera2Interop.Extender<>(previewBuilder);
   interop.setSessionCaptureCallback(new android.hardware.camera2.CameraCaptureSession.CaptureCallback(){
     @Override public void onCaptureCompleted(android.hardware.camera2.CameraCaptureSession source,
         CaptureRequest request, android.hardware.camera2.TotalCaptureResult result){
       if(session!=sessionGeneration||result.getFrameNumber()%30!=0)return;
       var crop=result.get(android.hardware.camera2.CaptureResult.SCALER_CROP_REGION);
       var iso=result.get(android.hardware.camera2.CaptureResult.SENSOR_SENSITIVITY);
       var shutter=result.get(android.hardware.camera2.CaptureResult.SENSOR_EXPOSURE_TIME);
       var focus=result.get(android.hardware.camera2.CaptureResult.CONTROL_AF_STATE);
       var ae=result.get(android.hardware.camera2.CaptureResult.CONTROL_AE_STATE);
       var nr=result.get(android.hardware.camera2.CaptureResult.NOISE_REDUCTION_MODE);
       var oisMode=result.get(android.hardware.camera2.CaptureResult.LENS_OPTICAL_STABILIZATION_MODE);
       var eisMode=result.get(android.hardware.camera2.CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE);
       String zoomRatio=android.os.Build.VERSION.SDK_INT>=30?
           String.valueOf(result.get(android.hardware.camera2.CaptureResult.CONTROL_ZOOM_RATIO)):"—";
       captureDiagnostics="Zoom hasil HAL: "+zoomRatio+" · Crop: "+crop+"\n"+
           "AF: "+focus+" · AE: "+ae+" · ISO: "+iso+" · Eksposur (ns): "+shutter+"\n"+
           "NR: "+nr+" · OIS: "+oisMode+" · EIS: "+eisMode;
     }
   });
   stabilization="Bawaan kamera";
   if(!fallback){
     if(videoMode&&supports(eis,CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)){
       previewBuilder.setPreviewStabilizationEnabled(true);
       stabilization="Stabilisasi preview dan video diminta";
     }else if(videoMode&&supports(eis,CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)){
       interop.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
           CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON);
       stabilization="EIS video diminta";
     }else if(!videoMode&&supports(eis,CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)){
       previewBuilder.setPreviewStabilizationEnabled(true);
       stabilization="Stabilisasi preview diminta";
     }else if(supports(ois,CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)){
       interop.setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
           CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON);
       stabilization="OIS diminta";
     }
   }
   Preview preview=previewBuilder.build();
   preview.setSurfaceProvider(view.getSurfaceProvider());
   UseCaseGroup.Builder group=new UseCaseGroup.Builder().addUseCase(preview);
   if(videoMode){
     boolean economy=fallback||thermalStatus()>=PowerManager.THERMAL_STATUS_MODERATE;
     Quality quality=economy?Quality.HD:Quality.FHD;
     Recorder recorder=new Recorder.Builder()
             .setQualitySelector(QualitySelector.from(quality,FallbackStrategy.lowerQualityOrHigherThan(quality)))
         .build();
     video=VideoCapture.withOutput(recorder);
     capture=null;group.addUseCase(video);
   }else{
     boolean maximum=!fallback&&highResolution&&thermalStatus()<PowerManager.THERMAL_STATUS_MODERATE;
     ImageCapture.Builder photos=new ImageCapture.Builder()
         .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(97);
     if(!fallback){
       var resolution=new ResolutionSelector.Builder().setAspectRatioStrategy(aspect);
       if(maximum){
         resolution.setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
             .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY);
       }else{
         resolution.setResolutionStrategy(new ResolutionStrategy(new Size(4000,3000),
             ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER));
       }
       photos.setResolutionSelector(resolution.build());
     }
     capture=photos.build();
     video=null;group.addUseCase(capture);
   }
   // FIT_CENTER uses the complete preview stream. A view-shaped viewport would crop its output.
   camera=cameraProvider.bindToLifecycle(this,selector,group.build());
   ZoomState state=camera.getCameraInfo().getZoomState().getValue();
   minZoom=state==null?1f:state.getMinZoomRatio();
   maxZoom=state==null?1f:ZoomPolicy.upper(minZoom,state.getMaxZoomRatio());
   appliedNative=state==null?1f:state.getZoomRatio();
   zoom=ZoomPolicy.clamp(zoom,minZoom,ZoomPolicy.DISPLAY_MAX);
   renderZoom();
   ResolutionInfo previewResolution=preview.getResolutionInfo();
   String output=videoMode?"Mode video":"Foto "+dimension(capture.getResolutionInfo());
   resolutionLabel.setText("Preview "+dimension(previewResolution)+" · "+output);
 }

 private static String dimension(ResolutionInfo info){
   return info==null?"—":info.getResolution().toString();
 }

 private static boolean supports(int[] modes,int value){
   if(modes!=null)for(int mode:modes)if(mode==value)return true;
   return false;
 }

 private void chooseCamera(){
   if(cameraProvider==null||busy||starting||recording!=null)return;
   var infos=cameraProvider.getAvailableCameraInfos();
   String[] ids=new String[infos.size()];
   String[] names=new String[infos.size()];
   for(int i=0;i<infos.size();i++){
     Camera2CameraInfo info=Camera2CameraInfo.from(infos.get(i));
     ids[i]=info.getCameraId();
     Integer facing=info.getCameraCharacteristic(CameraCharacteristics.LENS_FACING);
     names[i]=facingName(facing)+" · ID "+ids[i];
   }
   new android.app.AlertDialog.Builder(this).setTitle("Kamera yang dapat dibuka").setItems(names,(dialog,index)->{
     String id=ids[index];
     selector=new CameraSelector.Builder().addCameraFilter(candidates->{
       var result=new java.util.ArrayList<CameraInfo>();
       for(CameraInfo candidate:candidates)
         if(Camera2CameraInfo.from(candidate).getCameraId().equals(id))result.add(candidate);
       return result;
     }).build();
     zoom=1f;start();
   }).show();
 }

 private void queueZoom(float ratio){
   if(busy||starting||camera==null)return;
   zoom=ZoomPolicy.clamp(ratio,minZoom,ZoomPolicy.DISPLAY_MAX);
   slider.setProgress(ZoomPolicy.progress(zoom,minZoom,ZoomPolicy.DISPLAY_MAX));
   if(!zoomQueued){zoomQueued=true;zoomHandler.postDelayed(zoomTask,32);}
   refreshControls();
 }

 private void flushZoom(){
   zoomHandler.removeCallbacks(zoomTask);zoomQueued=false;apply(zoom);
 }

 private void renderZoom(){
   slider.setProgress(ZoomPolicy.progress(zoom,minZoom,ZoomPolicy.DISPLAY_MAX));
   float scale=ZoomPolicy.extraScale(zoom,appliedNative,maxZoom);
   if(view.getScaleX()!=scale){
     view.setScaleX(scale);
     view.setScaleY(scale);
   }
   label.setText(scale>1f?
       String.format(java.util.Locale.US,"%.1f× · DIGITAL PREVIEW (HAL %.1f×)",appliedNative*scale,appliedNative):
       String.format(java.util.Locale.US,"%.1f× · CAMERA2",appliedNative));
 }

 private void refreshControls(){
   boolean ready=camera!=null&&!starting;
   shot.setEnabled(ready&&!busy&&!settling&&!zoomQueued&&!focusing&&recording==null);
   recordButton.setEnabled(ready&&!busy);
   slider.setEnabled(ready&&!busy);
   presets.forEach((value,button)->button.setEnabled(ready&&!busy&&value>=minZoom));
 }

 private void apply(float ratio){
   if(busy||starting||camera==null||settling)return;
   float target=ZoomPolicy.halTarget(ratio,minZoom,maxZoom);
   if(Math.abs(target-appliedNative)<0.001f){renderZoom();refreshControls();return;}
   settling=true;
   refreshControls();
   int generation=++zoomGeneration;
   var request=camera.getCameraControl().setZoomRatio(target);
   request.addListener(()->{
     if(isDestroyed()||generation!=zoomGeneration)return;
     settling=false;
     try{
       request.get();
       appliedNative=target;
     }catch(Exception failure){
       ZoomState actual=camera.getCameraInfo().getZoomState().getValue();
       if(actual!=null)appliedNative=actual.getZoomRatio();
       if(Math.abs(target-ZoomPolicy.halTarget(zoom,minZoom,maxZoom))<0.001f){
         zoom=appliedNative;renderZoom();refreshControls();return;
       }
     }
     renderZoom();
     if(!zoomQueued&&Math.abs(target-ZoomPolicy.halTarget(zoom,minZoom,maxZoom))>=0.001f)apply(zoom);
     else refreshControls();
   },ContextCompat.getMainExecutor(this));
 }
 boolean infinityActive=false; Button infinityButton;
 @androidx.camera.camera2.interop.ExperimentalCamera2Interop
 void infinityFocus(Button button){if(camera==null||busy||starting||settling||recording!=null||focusing)return;try{var info=androidx.camera.camera2.interop.Camera2CameraInfo.from(camera.getCameraInfo());int[] modes=info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);Float distance=info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);boolean manual=false;if(modes!=null)for(int m:modes)if(m==android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_OFF)manual=true;if(!manual||distance==null||distance<=0){toast("Fokus manual tidak tersedia");return;}var control=androidx.camera.camera2.interop.Camera2CameraControl.from(camera.getCameraControl());boolean enable=!infinityActive;var options=new androidx.camera.camera2.interop.CaptureRequestOptions.Builder();if(enable){focusLocked=false;if(focusButton!=null)focusButton.setText("KUNCI FOKUS JAUH");camera.getCameraControl().cancelFocusAndMetering();options.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE,android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_OFF);options.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.LENS_FOCUS_DISTANCE,0f);}button.setEnabled(false);var future=enable?control.setCaptureRequestOptions(options.build()):control.clearCaptureRequestOptions();future.addListener(()->{button.setEnabled(true);try{future.get();infinityActive=enable;button.setText(enable?"INFINITY: ON":"FOKUS INFINITY");}catch(Exception e){toast("Pengaturan fokus gagal");}},ContextCompat.getMainExecutor(this));}catch(Exception e){toast("Fokus manual tidak tersedia");}}
 void focusAt(float x,float y){if(camera==null||busy||starting||settling||infinityActive)return;x=Math.max(0,Math.min(view.getWidth()-1,x));y=Math.max(0,Math.min(view.getHeight()-1,y)); MeteringPoint point=view.getMeteringPointFactory().createPoint(x,y,appliedNative>=5f?0.08f:0.12f); FocusMeteringAction.Builder builder=new FocusMeteringAction.Builder(point,FocusMeteringAction.FLAG_AF|FocusMeteringAction.FLAG_AE);if(focusLocked)builder.disableAutoCancel();else builder.setAutoCancelDuration(5,java.util.concurrent.TimeUnit.SECONDS);FocusMeteringAction action=builder.build();if(!camera.getCameraInfo().isFocusMeteringSupported(action)){focusLocked=false;if(focusButton!=null)focusButton.setText("KUNCI FOKUS JAUH");toast("Fokus sentuh tidak didukung");return;} final int generation=++focusGeneration; focusing=true; shot.setEnabled(false); var result=camera.getCameraControl().startFocusAndMetering(action);result.addListener(()->{if(isDestroyed()||generation!=focusGeneration)return;focusing=false;shot.setEnabled(!busy&&!settling&&recording==null);try{if(!result.get().isFocusSuccessful()){focusLocked=false;if(focusButton!=null)focusButton.setText("KUNCI FOKUS JAUH");camera.getCameraControl().cancelFocusAndMetering();toast("Fokus belum terkunci, coba lagi");}else if(focusLocked)toast("Fokus terkunci");}catch(Exception ignored){}},ContextCompat.getMainExecutor(this));}
 void toggleVideo(){if(busy||starting||camera==null)return;if(recording!=null){recordButton.setEnabled(false);recording.stop();return;}if(!videoMode){if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},2);videoMode=true;recordButton.setText("● REKAM VIDEO");shot.setText("KEMBALI KE FOTO");start();return;}if(video==null||settling||zoomQueued||focusing||starting)return;if(thermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE){toast("Perangkat panas. Tunggu sebelum merekam.");return;}video.setTargetRotation(view.getDisplay().getRotation());try{shot.setEnabled(false);ContentValues values=new ContentValues();values.put(MediaStore.Video.Media.DISPLAY_NAME,"STD_"+System.currentTimeMillis()+".mp4");values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");values.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/IING STD Zoom");MediaStoreOutputOptions output=new MediaStoreOutputOptions.Builder(getContentResolver(),MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build();PendingRecording pending=video.getOutput().prepareRecording(this,output);if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)pending=pending.withAudioEnabled();recording=pending.start(ContextCompat.getMainExecutor(this),event->{if(event instanceof VideoRecordEvent.Finalize){recording=null;if(isDestroyed())return;shot.setEnabled(true);recordButton.setEnabled(true);recordButton.setText("● REKAM VIDEO");toast(((VideoRecordEvent.Finalize)event).hasError()?"Video gagal: "+((VideoRecordEvent.Finalize)event).getError():"Video tersimpan");}});recordButton.setText("■ STOP VIDEO");}catch(Exception e){recording=null;shot.setEnabled(true);recordButton.setEnabled(true);recordButton.setText("● REKAM VIDEO");toast("Rekam gagal: "+e.getMessage());}}
 void shoot(){
   if(busy||starting||camera==null||recording!=null||focusing)return;
   flushZoom();
   if(settling)return;
   if(videoMode){
     videoMode=false;
     shot.setText("● AMBIL FOTO");recordButton.setText("MODE VIDEO");start();
     return;
   }
   if(capture==null)return;
   busy=true;refreshControls();
   ContentValues values=new ContentValues();
   values.put(MediaStore.Images.Media.DISPLAY_NAME,"STD_"+System.currentTimeMillis()+".jpg");
   values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
   values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/IING STD Zoom");
   var destination=new ImageCapture.OutputFileOptions.Builder(getContentResolver(),
       MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values).build();
   capture.setTargetRotation(view.getDisplay().getRotation());
   try{
     capture.takePicture(destination,ContextCompat.getMainExecutor(this),new ImageCapture.OnImageSavedCallback(){
       @Override public void onImageSaved(ImageCapture.OutputFileResults result){
         finishShot();toast("Foto tersimpan");
       }
       @Override public void onError(ImageCaptureException error){
         finishShot();toast("Foto gagal disimpan: "+error.getMessage());
       }
     });
   }catch(RuntimeException failure){finishShot();toast("Foto gagal: "+failure.getMessage());}
 }

 private int thermalStatus(){
   PowerManager power=getSystemService(PowerManager.class);
   return power==null?PowerManager.THERMAL_STATUS_NONE:power.getCurrentThermalStatus();
 }
 void exposure(){if(camera==null)return;ExposureState e=camera.getCameraInfo().getExposureState();if(!e.isExposureCompensationSupported())return;android.util.Range<Integer> range=e.getExposureCompensationRange();int target=mode==3?-2:mode==2?1:0;camera.getCameraControl().setExposureCompensationIndex(Math.max(range.getLower(),Math.min(range.getUpper(),target)));}
 private void finishShot(){busy=false;if(!isDestroyed())refreshControls();}
 @Override protected void onDestroy(){
   zoomHandler.removeCallbacks(zoomTask);
   if(recording!=null)recording.stop();
   super.onDestroy();
 }
 void toast(String message){
   if(!isDestroyed())Toast.makeText(this,message,Toast.LENGTH_SHORT).show();
 }
 private static String facingName(Integer facing){
   if(facing==null)return "Tidak diketahui";
   switch(facing){
     case CameraCharacteristics.LENS_FACING_BACK:return "Belakang";
     case CameraCharacteristics.LENS_FACING_FRONT:return "Depan";
     default:return "Eksternal";
   }
 }

 void showCameraCapabilities(){
   StringBuilder report=new StringBuilder();
   if(camera!=null){
     report.append(resolutionLabel.getText()).append("\n");
     report.append(stabilization).append("\nZoom Camera2 aktif: ").append(minZoom)
         .append("–").append(maxZoom).append("×\n").append(captureDiagnostics).append("\n\n");
   }
   try{
     var manager=getSystemService(android.hardware.camera2.CameraManager.class);
     var standalone=new java.util.LinkedHashSet<String>(java.util.Arrays.asList(manager.getCameraIdList()));
     var ids=new java.util.LinkedHashSet<String>(standalone);
     for(String id:standalone){
       try{ids.addAll(manager.getCameraCharacteristics(id).getPhysicalCameraIds());}
       catch(Exception error){report.append("ID ").append(id).append(": ").append(error.getMessage()).append("\n");}
     }
     for(String id:ids){
       report.append("ID ").append(id).append(standalone.contains(id)?"\n":" · sensor fisik\n");
       try{
         var ch=manager.getCameraCharacteristics(id);
         report.append(facingName(ch.get(CameraCharacteristics.LENS_FACING))).append("\n");
         report.append("Sensor: ").append(ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)).append("\n");
         report.append("Area aktif: ").append(ch.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)).append("\n");
         report.append("Panjang fokus (mm): ").append(java.util.Arrays.toString(
             ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS))).append("\n");
         report.append("AF: ").append(java.util.Arrays.toString(ch.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)))
             .append(" · EIS: ").append(java.util.Arrays.toString(ch.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)))
             .append(" · OIS: ").append(java.util.Arrays.toString(ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION))).append("\n");
         if(android.os.Build.VERSION.SDK_INT>=30){
           report.append("Rentang zoom Camera2: ").append(ch.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)).append("\n");
         }
         report.append("Zoom digital HAL: ").append(ch.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)).append("×\n");
         var map=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
         if(map!=null){
           appendSizes(report,"JPEG",map.getOutputSizes(ImageFormat.JPEG));
           appendSizes(report,"JPEG resolusi tinggi",map.getHighResolutionOutputSizes(ImageFormat.JPEG));
           appendSizes(report,"Preview",map.getOutputSizes(SurfaceTexture.class));
           appendSizes(report,"Video",map.getOutputSizes(android.media.MediaRecorder.class));
         }
         if(android.os.Build.VERSION.SDK_INT>=31){
           var maximum=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION);
           report.append("Sensor maksimum: ").append(ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE_MAXIMUM_RESOLUTION)).append("\n");
           if(maximum!=null){
             appendSizes(report,"JPEG mode sensor maksimum",maximum.getOutputSizes(ImageFormat.JPEG));
             appendSizes(report,"Preview mode sensor maksimum",maximum.getOutputSizes(SurfaceTexture.class));
           }
         }
       }catch(Exception error){report.append("Diagnostik terbatas: ").append(error.getMessage()).append("\n");}
       report.append("\n");
     }
   }catch(Exception error){report.append("Camera2: ").append(error.getMessage());}
   String result=report.toString();
   new android.app.AlertDialog.Builder(this).setTitle("Diagnostik Camera2").setMessage(result)
       .setPositiveButton("Tutup",null).setNeutralButton("Salin",(dialog,button)->{
         var clipboard=getSystemService(android.content.ClipboardManager.class);
         clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Camera2",result));
       }).show();
 }

 private static void appendSizes(StringBuilder report,String label,Size[] sizes){
   report.append(label).append(": ");
   if(sizes==null||sizes.length==0)report.append("—");
   else report.append(java.util.Arrays.toString(sizes));
   report.append("\n");
 }
}
