package id.std.superzoom;
import android.content.Context;
import android.graphics.Bitmap;
import ai.onnxruntime.*;
import java.nio.FloatBuffer;
import java.util.Collections;
final class NeuralVision {
 // Contract: float32 NCHW luminance [1,1,224,224] -> [1,1,672,672], normalized 0..1.
 static Bitmap enhance(Context context, Bitmap src, float crop) {
 if(crop<=1 || Math.min(src.getWidth(),src.getHeight())<48) return src;
 int w=src.getWidth(),h=src.getHeight();
 if((long)w*h>1500000 || Math.max(w,h)>2048) return src;
 long available=Runtime.getRuntime().maxMemory()-Runtime.getRuntime().totalMemory()+Runtime.getRuntime().freeMemory();
 if(available< (long)w*h*80+24000000L)return src;
 Bitmap output=null;
 try {
 android.os.PowerManager pm=(android.os.PowerManager)context.getSystemService(Context.POWER_SERVICE);
 if(pm!=null && pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_MODERATE)return src;
 byte[] model;
 try(java.io.InputStream in=context.getAssets().open("super_resolution.onnx");java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream()){
 byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>16000000)return src;bytes.write(buffer,0,n);}model=bytes.toByteArray();}
 OrtEnvironment env=OrtEnvironment.getEnvironment();
 try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
 opts.setIntraOpNumThreads(2);
 try(OrtSession session=env.createSession(model,opts)){
 if(session.getInputNames().size()!=1)return src;
 String name=session.getInputNames().iterator().next();
 int[] pixels=new int[w*h];src.getPixels(pixels,0,w,0,0,w,h);
 Bitmap scaled=Bitmap.createScaledBitmap(src,w*3,h*3,true);
 try{output=scaled.copy(Bitmap.Config.ARGB_8888,true);}finally{if(scaled!=src)scaled.recycle();}
 if(output==null)return src;
 int[] row=new int[w*3];float[] tile=new float[224*224];
 for(int ty=0;ty<h;ty+=208)for(int tx=0;tx<w;tx+=208){
 if(pm!=null&&pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_MODERATE)throw new IllegalStateException("Thermal limit");
 for(int y=0;y<224;y++)for(int x=0;x<224;x++){int p=pixels[Math.max(0,Math.min(h-1,ty+y-8))*w+Math.max(0,Math.min(w-1,tx+x-8))];tile[y*224+x]=PhotoProcessing.luma(p)/255f;}
 try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(tile),new long[]{1,1,224,224});OrtSession.Result result=session.run(Collections.singletonMap(name,tensor))){
 Object value=result.get(0).getValue();if(!(value instanceof float[][][][]))throw new IllegalStateException("Unexpected output");
 float[][] plane=((float[][][][])value)[0][0];if(plane.length!=672||java.util.Arrays.stream(plane).anyMatch(line->line==null||line.length!=672))throw new IllegalStateException("Unexpected scale");
 int tw=Math.min(208,w-tx)*3,th=Math.min(208,h-ty)*3;
 for(int y=0;y<th;y++){output.getPixels(row,0,tw,tx*3,ty*3+y,tw,1);
 for(int x=0;x<tw;x++){float v=plane[y+24][x+24];if(!Float.isFinite(v))throw new IllegalStateException("Invalid output");int p=row[x],base=PhotoProcessing.luma(p);int delta=Math.max(-24,Math.min(24,Math.round(Math.max(0f,Math.min(1f,v))*255)-base));if(base<20||base>235)delta/=2;row[x]=0xff000000|(PhotoProcessing.clamp(((p>>16)&255)+delta)<<16)|(PhotoProcessing.clamp(((p>>8)&255)+delta)<<8)|PhotoProcessing.clamp((p&255)+delta);}
 output.setPixels(row,0,tw,tx*3,ty*3+y,tw,1);}
 }
 }return output;
 }}
 }catch(Exception|LinkageError|OutOfMemoryError e){if(output!=null)output.recycle();return src;}
 }
}
