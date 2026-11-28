package id.std.superzoom;
import android.graphics.Bitmap;
final class PhotoProcessing {
 static Bitmap apply(Bitmap src,int mode){
 if(mode==0)return src;
 int w=src.getWidth(),h=src.getHeight();
 if((long)w*h>12000000L||w<3||h<3)return src;
 Bitmap dst=src.copy(Bitmap.Config.ARGB_8888,true);
 int[] a=new int[w],b=new int[w],c=new int[w],out=new int[w];
 src.getPixels(a,0,w,0,0,w,1);src.getPixels(b,0,w,0,1,w,1);
 for(int y=1;y<h-1;y++){src.getPixels(c,0,w,0,y+1,w,1);out[0]=b[0];out[w-1]=b[w-1];
 for(int x=1;x<w-1;x++){int v=0xff000000;for(int shift=0;shift<=16;shift+=8){int center=(b[x]>>shift)&255;int avg=(((a[x]>>shift)&255)+((c[x]>>shift)&255)+((b[x-1]>>shift)&255)+((b[x+1]>>shift)&255))/4;int n=mode==2?(center*2+avg)/3: center+(center-avg)/2;if(mode==2)n=(int)(255*Math.pow(n/255.0,0.85));v|=Math.max(0,Math.min(255,n))<<shift;}out[x]=v;}dst.setPixels(out,0,w,0,y,w,1);int[] t=a;a=b;b=c;c=t;}
 return dst;
 }
}