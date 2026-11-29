package id.std.superzoom;
import android.graphics.Bitmap;
final class PhotoProcessing {
 static final int[] GAMMA=new int[256]; static {for(int i=0;i<256;i++)GAMMA[i]=(int)Math.round(255*Math.pow(i/255.0,0.85));}
 static Bitmap upscale(Bitmap src,float crop){if(crop<=1)return src;int w=src.getWidth(),h=src.getHeight();float factor=Math.min(4f,Math.min(1920f/Math.max(w,h),(float)Math.sqrt(3000000.0/((long)w*h))));if(factor<=1.05f)return src;return Bitmap.createScaledBitmap(src,Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)),true);}

 static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
 static int clamp(int n){return Math.max(0,Math.min(255,n));}
 static Bitmap apply(Bitmap src,int mode){
 if(mode==0)return src;
 int w=src.getWidth(),h=src.getHeight();
 if((long)w*h>12000000L||w<3||h<3)return src;
 Bitmap dst=src.copy(Bitmap.Config.ARGB_8888,true);
 int[] a=new int[w],b=new int[w],c=new int[w],out=new int[w];
 src.getPixels(a,0,w,0,0,w,1);src.getPixels(b,0,w,0,1,w,1);
 for(int y=1;y<h-1;y++){src.getPixels(c,0,w,0,y+1,w,1);out[0]=b[0];out[w-1]=b[w-1];
 for(int x=1;x<w-1;x++){int center=luma(b[x]);int avg=(luma(a[x])+luma(c[x])+luma(b[x-1])+luma(b[x+1]))/4;int delta=center-avg;int magnitude=Math.abs(delta);int adjustment;if(mode==2){int smooth=magnitude<18?(center*2+avg)/3:center;adjustment=GAMMA[smooth]-center;}else{int boost=magnitude<5?0:Math.min(mode==3?18:24,magnitude/2);adjustment=delta<0?-boost:boost;}int pixel=b[x];int red=(pixel>>16)&255,green=(pixel>>8)&255,blue=pixel&255;adjustment=Math.max(-Math.min(red,Math.min(green,blue)),Math.min(255-Math.max(red,Math.max(green,blue)),adjustment));out[x]=0xff000000|(clamp(red+adjustment)<<16)|(clamp(green+adjustment)<<8)|clamp(blue+adjustment);}dst.setPixels(out,0,w,0,y,w,1);int[] t=a;a=b;b=c;c=t;}
 return dst;
 }
}