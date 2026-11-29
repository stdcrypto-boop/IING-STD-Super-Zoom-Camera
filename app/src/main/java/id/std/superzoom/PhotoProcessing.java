package id.std.superzoom;
import android.graphics.Bitmap;
final class PhotoProcessing {
 static final int[] GAMMA=new int[256];
 static {for(int i=0;i<256;i++)GAMMA[i]=(int)Math.round(255*Math.pow(i/255.0,0.88));}
 static Bitmap upscale(Bitmap src,float crop){
 if(!Float.isFinite(crop)||crop<=1)return src;
 int w=src.getWidth(),h=src.getHeight();
 float factor=Math.min(4f,Math.min(1920f/Math.max(w,h),(float)Math.sqrt(3000000.0/((long)w*h))));
 if(factor<=1.05f)return src;
 return Bitmap.createScaledBitmap(src,Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)),true);
 }
 static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
 static int clamp(int n){return Math.max(0,Math.min(255,n));}
 static int weighted(int center,int neighbor,int threshold){return Math.abs(center-neighbor)<=threshold?neighbor:center;}
 static Bitmap apply(Bitmap src,int mode){
 if(mode<1||mode>3)return src;
 int w=src.getWidth(),h=src.getHeight();
 if((long)w*h>12000000L||w<3||h<3)return src;
 Bitmap dst=src.copy(Bitmap.Config.ARGB_8888,true);
 if(dst==null)return src;
 int[] a=new int[w],b=new int[w],c=new int[w],out=new int[w];
 src.getPixels(a,0,w,0,0,w,1);src.getPixels(b,0,w,0,1,w,1);
 for(int y=1;y<h-1;y++){
 src.getPixels(c,0,w,0,y+1,w,1);out[0]=b[0];out[w-1]=b[w-1];
 for(int x=1;x<w-1;x++){
 int center=luma(b[x]),north=luma(a[x]),south=luma(c[x]),west=luma(b[x-1]),east=luma(b[x+1]);
 int avg=(north+south+west+east)/4,delta=center-avg,magnitude=Math.abs(delta);
 int low=Math.min(center,Math.min(Math.min(north,south),Math.min(west,east)));
 int high=Math.max(center,Math.max(Math.max(north,south),Math.max(west,east)));
 int adjustment;
 if(mode==2){
 int smooth=(4*center+weighted(center,north,18)+weighted(center,south,18)+weighted(center,west,18)+weighted(center,east,18))/8;
 adjustment=GAMMA[smooth]-center;
 }else{
 int threshold=center<32?10:5;
 int boost=magnitude<threshold?0:Math.min(mode==3?14:20,(magnitude-threshold)/2);
 if(high-low<12)boost=0;
 adjustment=delta<0?-boost:boost;
 adjustment=Math.max(low-5-center,Math.min(high+5-center,adjustment));
 if(center>235||center<20)adjustment/=2;
 }
 int pixel=b[x],red=(pixel>>16)&255,green=(pixel>>8)&255,blue=pixel&255;
 adjustment=Math.max(-Math.min(red,Math.min(green,blue)),Math.min(255-Math.max(red,Math.max(green,blue)),adjustment));
 out[x]=(pixel&0xff000000)|(clamp(red+adjustment)<<16)|(clamp(green+adjustment)<<8)|clamp(blue+adjustment);
 }
 dst.setPixels(out,0,w,0,y,w,1);int[] t=a;a=b;b=c;c=t;
 }
 return dst;
 }
}
