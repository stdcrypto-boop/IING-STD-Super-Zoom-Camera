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
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import java.util.concurrent.Executors;

public class MainActivity extends ComponentActivity {
 PreviewView view; Camera camera; ImageCapture capture; TextView label; SeekBar slider; float zoom=1, extra=1; boolean busy=false, settling=false; Button shot; final java.util.concurrent.ExecutorService worker=Executors.newSingleThreadExecutor();
 @Override public void onCreate(Bundle b){super.onCreate(b);
 LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xff101010);
 label=new TextView(this);label.setTextColor(0xffffcf70);label.setTextSize(22);label.setGravity(17);label.setText("SUPER ZOOM • 1x");root.addView(label);
 FrameLayout frame=new FrameLayout(this);frame.setClipChildren(true);view=new PreviewView(this);view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);frame.addView(view,new FrameLayout.LayoutParams(-1,-1));View cross=new View(this){@Override protected void onDraw(Canvas canvas){Paint p=new Paint(3);p.setColor(0xaaffcf70);p.setStrokeWidth(2);float x=getWidth()/2f,y=getHeight()/2f;canvas.drawLine(x-22,y,x-7,y,p);canvas.drawLine(x+7,y,x+22,y,p);canvas.drawLine(x,y-22,x,y-7,p);canvas.drawLine(x,y+7,x,y+22,p);}};frame.addView(cross,new FrameLayout.LayoutParams(-1,-1));root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
 slider=new SeekBar(this);slider.setMax(1000);root.addView(slider);slider.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));slider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));
 slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u) apply((float)Math.pow(500,p/1000.0));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
 HorizontalScrollView scroll=new HorizontalScrollView(this);LinearLayout buttons=new LinearLayout(this);for(int z:new int[]{1,5,10,20,50,100,200,500}){Button x=new Button(this);x.setText(z+"x");x.setOnClickListener(v->{slider.setProgress((int)(1000*Math.log(z)/Math.log(500)));apply(z);});buttons.addView(x);}scroll.addView(buttons);root.addView(scroll);TextView hint=new TextView(this);hint.setText("Zoom ekstrem digital • detail bergantung pada sensor");hint.setGravity(17);hint.setTextColor(0xffcccccc);root.addView(hint);
 shot=new Button(this);shot.setEnabled(false);shot.setText("● AMBIL FOTO");shot.setTextColor(0xff302000);shot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffffcf70));root.addView(shot);shot.setOnClickListener(v->shoot());
 frame.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_UP&&camera!=null){camera.getCameraControl().startFocusAndMetering(new FocusMeteringAction.Builder(view.getMeteringPointFactory().createPoint(view.getWidth()/2f+(e.getX()-view.getWidth()/2f)/extra,view.getHeight()/2f+(e.getY()-view.getHeight()/2f)/extra)).build());}return true;});
 setContentView(root);if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)view.post(this::start);else requestPermissions(new String[]{Manifest.permission.CAMERA},1);
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)start();}
 void start(){var f=ProcessCameraProvider.getInstance(this);f.addListener(()->{try{var provider=f.get();Preview preview=new Preview.Builder().build();preview.setSurfaceProvider(view.getSurfaceProvider());capture=new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build();provider.unbindAll();camera=provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,new UseCaseGroup.Builder().addUseCase(preview).addUseCase(capture).setViewPort(view.getViewPort()).build());apply(zoom);}catch(Exception e){toast("Kamera gagal: "+e.getMessage());}},ContextCompat.getMainExecutor(this));}
 void apply(float z){if(busy)return;zoom=z;if(camera==null)return;ZoomState state=camera.getCameraInfo().getZoomState().getValue();if(state==null)return;float nativeZoom=Math.min(z,state.getMaxZoomRatio());extra=z/nativeZoom;settling=true;shot.setEnabled(false);var future=camera.getCameraControl().setZoomRatio(nativeZoom);final float requested=z;future.addListener(()->{if(zoom!=requested)return;try{future.get();settling=false;shot.setEnabled(!busy);}catch(Exception e){settling=false;toast("Zoom gagal, pilih ulang");}},ContextCompat.getMainExecutor(this));view.setScaleX(extra);view.setScaleY(extra);label.setText(String.format(java.util.Locale.US,"SUPER ZOOM • %.1fx%s",z,extra>1?" DIGITAL":""));}
 void shoot(){if(capture==null||busy||settling)return;busy=true;slider.setEnabled(false);shot.setEnabled(false);final float crop=extra;capture.takePicture(worker,new ImageCapture.OnImageCapturedCallback(){@Override public void onCaptureSuccess(ImageProxy img){try{java.nio.ByteBuffer buf=img.getPlanes()[0].getBuffer();byte[] bytes=new byte[buf.remaining()];buf.get(bytes);Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(b==null)throw new Exception("Format foto tidak didukung");android.graphics.Rect bounds=img.getCropRect();int w=Math.max(1,(int)(bounds.width()/crop)),h=Math.max(1,(int)(bounds.height()/crop));Bitmap c=Bitmap.createBitmap(b,bounds.left+(bounds.width()-w)/2,bounds.top+(bounds.height()-h)/2,w,h);Matrix m=new Matrix();m.postRotate(img.getImageInfo().getRotationDegrees());Bitmap out=Bitmap.createBitmap(c,0,0,w,h,m,true);ContentValues values=new ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,"STD_"+System.currentTimeMillis()+".jpg");values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");values.put(MediaStore.Images.Media.IS_PENDING,1);values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/IING STD Zoom");var uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);if(uri==null)throw new Exception("Penyimpanan gagal");try{try(var stream=getContentResolver().openOutputStream(uri)){if(stream==null||!out.compress(Bitmap.CompressFormat.JPEG,95,stream))throw new Exception("Simpan gagal");}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);}catch(Exception error){getContentResolver().delete(uri,null,null);throw error;}toast("Foto tersimpan");}catch(Exception e){toast("Gagal: "+e.getMessage());}finally{img.close();finishShot();}}@Override public void onError(ImageCaptureException e){toast(e.getMessage());finishShot();}});}
 void finishShot(){runOnUiThread(()->{busy=false;slider.setEnabled(true);shot.setEnabled(!settling);});}
 @Override protected void onDestroy(){super.onDestroy();worker.shutdown();}
 void toast(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
}
