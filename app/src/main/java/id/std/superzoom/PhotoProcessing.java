package id.std.superzoom;
import android.graphics.Bitmap;
final class PhotoProcessing {
 static final int[] GAMMA=new int[256];
 static {for(int i=0;i<256;i++)GAMMA[i]=(int)Math.round(255*Math.pow(i/255.0,0.88));}
 // Offline edge-directed reconstruction, not a trained neural network.
 static Bitmap upscale(Bitmap src,float crop){
 if(!Float.isFinite(crop)||crop<=1)return src;
 int w=src.getWidth(),h=src.getHeight();
 if(Math.min(w,h)<48||(long)w*h>1500000L)return src;
 int scale=(long)w*h*16<=3000000L?4:2;
 if((long)w*h*scale*scale>6000000L)return src;
 int ow=w*scale,oh=h*scale;
 Bitmap dst=null;
 try{
 int[] input=new int[w*h],row=new int[ow];src.getPixels(input,0,w,0,0,w,h);
 dst=Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888);
 for(int y=0;y<oh;y++){
 float sy=Math.max(0,Math.min(h-1,(y+0.5f)/scale-0.5f));int y0=(int)sy,y1=Math.min(h-1,y0+1);float fy=sy-y0;
 for(int x=0;x<ow;x++){
 float sx=Math.max(0,Math.min(w-1,(x+0.5f)/scale-0.5f));int x0=(int)sx,x1=Math.min(w-1,x0+1);float fx=sx-x0;
 int a=input[y0*w+x0],b=input[y0*w+x1],c=input[y1*w+x0],d=input[y1*w+x1];
 float wa=(1-fx)*(1-fy),wb=fx*(1-fy),wc=(1-fx)*fy,wd=fx*fy;
 int horizontal=Math.abs(luma(a)-luma(b))+Math.abs(luma(c)-luma(d)),vertical=Math.abs(luma(a)-luma(c))+Math.abs(luma(b)-luma(d));
 if(horizontal>vertical*2+24){float t=fx<0.5f?fx*0.7f:1-(1-fx)*0.7f;wa=(1-t)*(1-fy);wb=t*(1-fy);wc=(1-t)*fy;wd=t*fy;}
 else if(vertical>horizontal*2+24){float t=fy<0.5f?fy*0.7f:1-(1-fy)*0.7f;wa=(1-fx)*(1-t);wb=fx*(1-t);wc=(1-fx)*t;wd=fx*t;}
 int p=0xff000000;for(int shift=0;shift<=16;shift+=8)p|=clamp(Math.round(((a>>shift)&255)*wa+((b>>shift)&255)*wb+((c>>shift)&255)*wc+((d>>shift)&255)*wd))<<shift;row[x]=p;
 }dst.setPixels(row,0,ow,0,y,ow,1);
 }return dst;
 }catch(RuntimeException|OutOfMemoryError e){if(dst!=null)dst.recycle();return src;}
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
 // Prefer the sharper exposure as the registration reference, without changing caller ownership.
 double sa=textureScore(a,w,h),sb=textureScore(b,w,h);
 if(sb>sa*1.20+2){int[] swap=a;a=b;b=swap;}
 
 int bx=0,by=0;double best=Double.MAX_VALUE,second=Double.MAX_VALUE;
 for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){
 long error=0;int n=0;for(int y=8;y<h-8;y+=4)for(int x=8;x<w-8;x+=4){error+=Math.abs(luma(a[y*w+x])-luma(b[(y+dy)*w+x+dx]));n++;}
 if(n==0)return reference;double score=(double)error/n;if(score<best){second=best;best=score;bx=dx;by=dy;}else second=Math.min(second,score);
 }
 if(best>6||second-best<0.25||Math.abs(bx)==4||Math.abs(by)==4)return reference;
 // Refine integer registration by minimizing interpolated luminance error.
 float fx=bx,fy=by;double refined=Double.MAX_VALUE;
 for(int iy=-2;iy<=2;iy++)for(int ix=-2;ix<=2;ix++){
 float dx=bx+ix*0.25f,dy=by+iy*0.25f;double error=0;int n=0;
 for(int y=8;y<h-8;y+=4)for(int x=8;x<w-8;x+=4){error+=Math.abs(luma(a[y*w+x])-luma(sample(b,w,h,x+dx,y+dy)));n++;}
 if(n>0&&error/n<refined){refined=error/n;fx=dx;fy=dy;}
 }
 if(refined>6)return reference;
 Bitmap result=reference.copy(Bitmap.Config.ARGB_8888,true);if(result==null)return reference;
 for(int y=4;y<h-4;y++)for(int x=4;x<w-4;x++){int i=y*w+x,p=a[i],q=sample(b,w,h,x+fx,y+fy);if(Math.abs(luma(p)-luma(q))>8||Math.abs(((p>>16)&255)-((q>>16)&255))>16||Math.abs(((p>>8)&255)-((q>>8)&255))>16||Math.abs((p&255)-(q&255))>16)continue;int red=(3*((p>>16)&255)+((q>>16)&255)+2)/4,green=(3*((p>>8)&255)+((q>>8)&255)+2)/4,blue=(3*(p&255)+(q&255)+2)/4;a[i]=(p&0xff000000)|(red<<16)|(green<<8)|blue;}
 result.setPixels(a,0,w,0,0,w,h);return result;
 }
 static int sample(int[] p,int w,int h,float x,float y){
 x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));
 int x0=(int)x,y0=(int)y,x1=Math.min(w-1,x0+1),y1=Math.min(h-1,y0+1);
 float u=x-x0,v=y-y0;int a=p[y0*w+x0],b=p[y0*w+x1],c=p[y1*w+x0],d=p[y1*w+x1],out=0xff000000;
 for(int s=0;s<=16;s+=8)out|=clamp(Math.round(((a>>s)&255)*(1-u)*(1-v)+((b>>s)&255)*u*(1-v)+((c>>s)&255)*(1-u)*v+((d>>s)&255)*u*v))<<s;
 return out;
 }
 // Bounded local contrast restoration for fine surface texture.
 static Bitmap restoreDetail(Bitmap src){
 int w=src.getWidth(),h=src.getHeight();if(w<5||h<5||(long)w*h>2000000)return src;
 Bitmap dst=null;
 try{
 int[] p=new int[w*h],row=new int[w];src.getPixels(p,0,w,0,0,w,h);
 dst=src.copy(Bitmap.Config.ARGB_8888,true);if(dst==null)return src;
 for(int y=2;y<h-2;y++){
 System.arraycopy(p,y*w,row,0,w);
 for(int x=2;x<w-2;x++){
 int i=y*w+x,v=luma(p[i]),sum=0,lo=255,hi=0;
 for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){int n=luma(p[i+dy*w+dx]);sum+=n;lo=Math.min(lo,n);hi=Math.max(hi,n);}
 int d=v-sum/25;if(hi-lo<18||Math.abs(d)<5||v<24||v>232)continue;
 int gain=Math.max(-10,Math.min(10,d/3));gain=Math.max(lo-v,Math.min(hi-v,gain));
 int q=p[i];row[x]=0xff000000|(clamp(((q>>16)&255)+gain)<<16)|(clamp(((q>>8)&255)+gain)<<8)|clamp((q&255)+gain);
 }dst.setPixels(row,0,w,0,y,w,1);
 }return dst;
 }catch(RuntimeException|OutOfMemoryError e){if(dst!=null)dst.recycle();return src;}
 }
 // Regularized iterative inverse of a mild cross-shaped blur kernel.
 static Bitmap deblur(Bitmap src){
 int w=src.getWidth(),h=src.getHeight(),n=w*h;
 if(w<5||h<5||(long)w*h>500000)return src;
 Bitmap dst=null;
 try{
 int[] pixels=new int[n];src.getPixels(pixels,0,w,0,0,w,h);
 float[] observed=new float[n],estimate=new float[n],next=new float[n];
 for(int i=0;i<n;i++)observed[i]=estimate[i]=next[i]=luma(pixels[i]);
 for(int k=0;k<3;k++){
 for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
 int i=y*w+x;float v=estimate[i],blur=.6f*v+.1f*(estimate[i-1]+estimate[i+1]+estimate[i-w]+estimate[i+w]);
 float residual=observed[i]-blur;
 next[i]=Math.max(0,Math.min(255,Math.max(observed[i]-12,Math.min(observed[i]+12,v+.65f*residual-.15f*(v-observed[i])))));
 }float[] swap=estimate;estimate=next;next=swap;
 }
 for(int i=0;i<n;i++){int p=pixels[i],d=Math.round(estimate[i]-observed[i]);if(observed[i]<24||observed[i]>232)d/=2;pixels[i]=0xff000000|(clamp(((p>>16)&255)+d)<<16)|(clamp(((p>>8)&255)+d)<<8)|clamp((p&255)+d);}
 dst=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);dst.setPixels(pixels,0,w,0,0,w,h);return dst;
 }catch(RuntimeException|OutOfMemoryError e){if(dst!=null)dst.recycle();return src;}
 }
 static double textureScore(int[] p,int w,int h){
 double sum=0;int n=0;
 for(int y=2;y<h-2;y+=3)for(int x=2;x<w-2;x+=3){
 int i=y*w+x,v=luma(p[i]);if(v<20||v>235)continue;
 int gx=luma(p[i+1])-luma(p[i-1]),gy=luma(p[i+w])-luma(p[i-w]);
 double edge=Math.max(0,Math.sqrt(gx*gx+gy*gy)-10);sum+=Math.min(2500,edge*edge);n++;
 }return n==0?0:sum/n;
 }
}
