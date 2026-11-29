package id.std.superzoom;
import android.content.Context;
import android.graphics.Bitmap;
import ai.onnxruntime.*;
import java.nio.FloatBuffer;
import java.util.Collections;
final class NeuralVision {
 // Contract: float32 NCHW luminance [1,1,224,224] -> [1,1,672,672], normalized 0..1.
 static String status="Belum dijalankan";
 static Bitmap enhance(Context context, Bitmap src, float crop) {
 if(crop<=1)return enhanceBounded(context,src,crop);
 android.os.PowerManager thermal=(android.os.PowerManager)context.getSystemService(Context.POWER_SERVICE);
 int heat=thermal==null?0:thermal.getCurrentThermalStatus();
 if(heat>=android.os.PowerManager.THERMAL_STATUS_SEVERE){status="Suhu tinggi ("+heat+")";return src;}
 long available=Runtime.getRuntime().maxMemory()-Runtime.getRuntime().totalMemory()+Runtime.getRuntime().freeMemory();
 long budget=Math.min(heat>=android.os.PowerManager.THERMAL_STATUS_MODERATE?350000L:1500000L,(available-40000000L)/56);
 if(budget<100000L){status="RAM tidak cukup";return src;}
 double scale=Math.min(1,Math.min(2048.0/Math.max(src.getWidth(),src.getHeight()),Math.sqrt((double)budget/((long)src.getWidth()*src.getHeight()))));
 if(scale>=1)return enhanceBounded(context,src,crop);
 Bitmap reduced=null;
 try{
 reduced=Bitmap.createScaledBitmap(src,Math.max(1,(int)(src.getWidth()*scale)),Math.max(1,(int)(src.getHeight()*scale)),true);
 Bitmap result=enhanceBounded(context,reduced,crop);
 if(result==reduced)return src;
 if((long)result.getWidth()*result.getHeight()<(long)src.getWidth()*src.getHeight()){result.recycle();status="AI adaptif terlalu kecil";return src;}
 return result;
 }catch(RuntimeException|OutOfMemoryError e){status="Adaptasi AI gagal";return src;}finally{if(reduced!=null&&reduced!=src)reduced.recycle();}
 }
 static Bitmap enhanceBounded(Context context, Bitmap src, float crop) {
 status="Ukuran/zoom tidak memenuhi syarat";if(crop<=1 || Math.min(src.getWidth(),src.getHeight())<48) return src;
 int w=src.getWidth(),h=src.getHeight();
 status="Batas dimensi AI";if((long)w*h>1500000 || Math.max(w,h)>2048) return src;
 long available=Runtime.getRuntime().maxMemory()-Runtime.getRuntime().totalMemory()+Runtime.getRuntime().freeMemory();
 status="RAM tersedia "+(available/1000000)+" MB";if(available< (long)w*h*48+32000000L)return src;
 Bitmap output=null;
 try {
 android.os.PowerManager pm=(android.os.PowerManager)context.getSystemService(Context.POWER_SERVICE);
 status="Suhu tinggi ("+(pm==null?0:pm.getCurrentThermalStatus())+")";if(pm!=null && pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)return src;
 status="Membaca model";byte[] model;
 try(java.io.InputStream in=context.getAssets().open("super_resolution.onnx");java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream()){
 byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>16000000)return src;bytes.write(buffer,0,n);}model=bytes.toByteArray();}
 status="Memulai ONNX";OrtEnvironment env=OrtEnvironment.getEnvironment();
 try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
 opts.setInterOpNumThreads(1);
 opts.setIntraOpNumThreads(pm!=null&&pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_MODERATE?1:2);
 try(OrtSession session=env.createSession(model,opts)){
 if(session.getInputNames().size()!=1)return src;
 String name=session.getInputNames().iterator().next();
 int[] pixels=new int[w*h];src.getPixels(pixels,0,w,0,0,w,h);
 output=Bitmap.createBitmap(w*3,h*3,Bitmap.Config.ARGB_8888);
 android.graphics.Canvas canvas=new android.graphics.Canvas(output);
 canvas.drawBitmap(src,null,new android.graphics.Rect(0,0,w*3,h*3),new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
 if(output==null)return src;
 int[] row=new int[w*3];float[] tile=new float[224*224];
 for(int ty=0;ty<h;ty+=208)for(int tx=0;tx<w;tx+=208){
 if(pm!=null&&pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)throw new IllegalStateException("Suhu meningkat, AI dihentikan");
 for(int y=0;y<224;y++)for(int x=0;x<224;x++){int p=pixels[Math.max(0,Math.min(h-1,ty+y-8))*w+Math.max(0,Math.min(w-1,tx+x-8))];tile[y*224+x]=PhotoProcessing.luma(p)/255f;}
 try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(tile),new long[]{1,1,224,224});OrtSession.Result result=session.run(Collections.singletonMap(name,tensor))){
 Object value=result.get(0).getValue();if(!(value instanceof float[][][][]))throw new IllegalStateException("Unexpected output");
 float[][] plane=((float[][][][])value)[0][0];if(plane.length!=672||java.util.Arrays.stream(plane).anyMatch(line->line==null||line.length!=672))throw new IllegalStateException("Unexpected scale");
 int tw=Math.min(208,w-tx)*3,th=Math.min(208,h-ty)*3;
 for(int y=0;y<th;y++){output.getPixels(row,0,tw,tx*3,ty*3+y,tw,1);
 for(int x=0;x<tw;x++){float v=plane[y+24][x+24];if(!Float.isFinite(v))throw new IllegalStateException("Invalid output");int p=row[x],base=PhotoProcessing.luma(p);int delta=Math.max(-24,Math.min(24,Math.round(Math.max(0f,Math.min(1f,v))*255)-base));if(base<20||base>235)delta/=2;row[x]=0xff000000|(PhotoProcessing.clamp(((p>>16)&255)+delta)<<16)|(PhotoProcessing.clamp(((p>>8)&255)+delta)<<8)|PhotoProcessing.clamp((p&255)+delta);}
 output.setPixels(row,0,tw,tx*3,ty*3+y,tw,1);}
 }
 }status="AI Neural";return output;
 }}
 }catch(Exception|LinkageError|OutOfMemoryError e){status=e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());if(status.length()>160)status=status.substring(0,160);if(output!=null)output.recycle();return src;}
 }
}
