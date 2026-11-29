package id.std.superzoom;
import android.graphics.Bitmap;
final class PhotoProcessing {
 static final int[] GAMMA=new int[256];
 static {for(int i=0;i<256;i++)GAMMA[i]=(int)Math.round(255*Math.pow(i/255.0,0.88));}
 static Bitmap upscale(Bitmap src,float crop){
 if(!Float.isFinite(crop)||crop<=1)return src;
 int w=src.getWidth(),h=src.getHeight();
 float factor=Math.min(2f,Math.min(1920f/Math.max(w,h),(float)Math.sqrt(3000000.0/((long)w*h))));
 if(factor<=1.05f||Math.min(w,h)<48)return src;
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
 int threshold=center<32?12:6;
 int boost=magnitude<threshold?0:Math.min(mode==3?12:16,(magnitude-threshold)/2);
 if(high-low<16)boost=0;
 adjustment=delta<0?-boost:boost;
 adjustment=Math.max(low-2-center,Math.min(high+2-center,adjustment));
 if(center>225||center<28)adjustment/=2;
 }
 int pixel=b[x],red=(pixel>>16)&255,green=(pixel>>8)&255,blue=pixel&255;
 adjustment=Math.max(-Math.min(red,Math.min(green,blue)),Math.min(255-Math.max(red,Math.max(green,blue)),adjustment));
 out[x]=(pixel&0xff000000)|(clamp(red+adjustment)<<16)|(clamp(green+adjustment)<<8)|clamp(blue+adjustment);
 }
 dst.setPixels(out,0,w,0,y,w,1);int[] t=a;a=b;b=c;c=t;
 }
 return dst;
 }
 // Conservative registered-frame fusion. Caller retains ownership of inputs.
 static Bitmap fuse(Bitmap reference,Bitmap candidate){
 int w=reference.getWidth(),h=reference.getHeight();
 if(w!=candidate.getWidth()||h!=candidate.getHeight()||w<32||h<32||(long)w*h>2000000)return reference;
 int[] a=new int[w*h],b=new int[w*h];reference.getPixels(a,0,w,0,0,w,h);candidate.getPixels(b,0,w,0,0,w,h);
 int bx=0,by=0;double best=Double.MAX_VALUE,second=Double.MAX_VALUE;
 for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){
 long error=0;int n=0;for(int y=8;y<h-8;y+=4)for(int x=8;x<w-8;x+=4){error+=Math.abs(luma(a[y*w+x])-luma(b[(y+dy)*w+x+dx]));n++;}
 if(n==0)return reference;double score=(double)error/n;if(score<best){second=best;best=score;bx=dx;by=dy;}else second=Math.min(second,score);
 }
 if(best>6||second-best<0.25||Math.abs(bx)==4||Math.abs(by)==4)return reference;
 Bitmap result=reference.copy(Bitmap.Config.ARGB_8888,true);if(result==null)return reference;
 for(int y=4;y<h-4;y++)for(int x=4;x<w-4;x++){int i=y*w+x,p=a[i],q=b[(y+by)*w+x+bx];if(Math.abs(luma(p)-luma(q))>8||Math.abs(((p>>16)&255)-((q>>16)&255))>16||Math.abs(((p>>8)&255)-((q>>8)&255))>16||Math.abs((p&255)-(q&255))>16)continue;int red=(3*((p>>16)&255)+((q>>16)&255)+2)/4,green=(3*((p>>8)&255)+((q>>8)&255)+2)/4,blue=(3*(p&255)+(q&255)+2)/4;a[i]=(p&0xff000000)|(red<<16)|(green<<8)|blue;}
 result.setPixels(a,0,w,0,0,w,h);return result;
 }
}
