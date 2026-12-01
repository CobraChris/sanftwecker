package com.cobrachris.sanftwecker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;

/**
 * Photographic moss surface. All natural texture comes from the bundled,
 * text-free generated artwork atlas. No random noise, repeated full-card images,
 * animations, network access or changes to the native controls.
 */
final class MossSurface extends GradientDrawable {
    enum Kind { FOREST, CARD, SECONDARY, ACCENT }
    // Source regions of the 640x640 drawable-nodpi atlas.
    private static final Rect TOP = new Rect(0,0,640,72);
    private static final Rect BOTTOM = new Rect(0,72,640,120);
    private static final Rect LEFT = new Rect(0,120,64,400);
    private static final Rect RIGHT = new Rect(64,120,128,400);
    private static final Rect INTERIOR = new Rect(128,120,384,400);
    private static final Rect FOREST = new Rect(384,120,640,640);
    private static Bitmap photoAtlas;
    private static Bitmap organicAtlas;
    private static Bitmap materialAtlas;
    private static Bitmap controlsAtlas;
    private final Bitmap material, controls;
    private int cardFormat; // 0 auto, 1 portrait timer, 2 tall reminder
    private final Rect region=new Rect();
    private final int[] sx=new int[4],sy=new int[4];
    private final float[] dx=new float[4],dy=new float[4];
    private final Bitmap organic;
    private int variant;
    private final Paint tone=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect slice=new Rect();
    private final Bitmap artwork;
    private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF rect=new RectF();
    private final RectF dest=new RectF();
    private final Path clip=new Path();
    private final float radius,density;
    private final Kind kind;

    MossSurface(Context context,int color,float radius,Kind kind){
        super(Orientation.TOP_BOTTOM,kind==Kind.ACCENT
                ?new int[]{0xffc7cfaa,0xffaebc86,0xff889866}
                :kind==Kind.SECONDARY?new int[]{0xff465437,0xff35452c,0xff26341f}
                :new int[]{color,color,0xff192316});
        this.radius=radius;
        this.density=context.getResources().getDisplayMetrics().density;
        this.kind=kind;
        setCornerRadius(radius);
        if(kind==Kind.ACCENT)setStroke(Math.max(1,Math.round(density)),0xffa4af80);
        if(kind==Kind.SECONDARY)setStroke(Math.max(1,Math.round(density)),0xff62704d);
        artwork=texture(context);
        material=kind==Kind.CARD?materialTexture(context):null;
        controls=(kind==Kind.ACCENT||kind==Kind.SECONDARY)?controlsTexture(context):null;
        organic=kind==Kind.CARD&&material==null?organicTexture(context):null;
    }

    void setVariant(int value){variant=Math.floorMod(value,4);}
    void setCardFormat(int value){cardFormat=value;}

    private static synchronized Bitmap materialTexture(Context c){
        if(materialAtlas==null)materialAtlas=decode(c,R.drawable.moss_material_cards,720,2380,MossColorGrade.Surface.CARD);
        return materialAtlas;
    }
    private static synchronized Bitmap controlsTexture(Context c){
        if(controlsAtlas==null)controlsAtlas=decode(c,R.drawable.moss_material_controls,256,200,MossColorGrade.Surface.CONTROL);
        return controlsAtlas;
    }
    private static Bitmap decode(Context c,int id,int w,int h,MossColorGrade.Surface surface){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        options.inMutable=true;
        Bitmap image=BitmapFactory.decodeResource(c.getResources(),id,options);
        if(image!=null&&(image.getWidth()!=w||image.getHeight()!=h)){image.recycle();return null;}
        if(image!=null)gradeInPlace(image,surface);
        if(image!=null&&surface==MossColorGrade.Surface.CARD){
            integrateCardAtlas(image,texture(c));
            crispCardAtlas(image);
        }
        return image;
    }

    private static void gradeInPlace(Bitmap bitmap,MossColorGrade.Surface surface){
        // Done only at first atlas decode; reuse the same bitmap and a single
        // scanline buffer. No new texture, network, or per-frame allocation.
        int width=bitmap.getWidth();
        int[] row=new int[width];
        for(int y=0;y<bitmap.getHeight();y++){
            bitmap.getPixels(row,0,width,0,y,width,1);
            for(int x=0;x<width;x++)row[x]=MossColorGrade.apply(row[x],surface);
            bitmap.setPixels(row,0,width,0,y,width,1);
        }
    }

    // Each atlas region is processed separately. Reuse an existing photographic
    // moss texture and diffuse local light; no overlays or per-frame allocations.
    private static void integrateCardAtlas(Bitmap bitmap,Bitmap donor){
        if(donor==null)return;
        int tw=INTERIOR.width(),th=INTERIOR.height();
        int[] photo=new int[tw*th];
        donor.getPixels(photo,0,tw,INTERIOR.left,INTERIOR.top,tw,th);
        float mean=0f;
        for(int px:photo)mean+=MossColorGrade.luma(px);
        mean/=photo.length;
        if(bitmap.getHeight()==2380){
            for(int i=0;i<3;i++)integrateRegion(bitmap,0,i*270,720,270,photo,tw,th,mean,i);
            for(int i=0;i<4;i++)integrateRegion(bitmap,(i%2)*360,810+(i/2)*430,360,430,photo,tw,th,mean,i+3);
            integrateRegion(bitmap,0,1670,720,710,photo,tw,th,mean,7);
        }else{
            for(int i=0;i<4;i++)integrateRegion(bitmap,0,i*300,720,300,photo,tw,th,mean,i);
        }
    }
    private static int mirror(int p,int n){int a=Math.floorMod(p,2*n);return a<n?a:2*n-1-a;}
    private static void integrateRegion(Bitmap bitmap,int left,int top,int w,int h,
            int[] photo,int tw,int th,float mean,int variant){
        final int cell=16;
        int gw=(w+cell-1)/cell,gh=(h+cell-1)/cell;
        float[] grid=new float[gw*gh],weights=new float[gw*gh];
        int[] row=new int[w];
        for(int y=0;y<h;y++){
            bitmap.getPixels(row,0,w,left,top+y,w,1);
            for(int x=0;x<w;x++){
                int k=(y/cell)*gw+x/cell;
                float a=(row[x]>>>24)/255f;
                grid[k]+=a*MossColorGrade.luma(row[x]);weights[k]+=a;
            }
        }
        for(int i=0;i<grid.length;i++)grid[i]=weights[i]>0?grid[i]/weights[i]:0f;
        float[] light=new float[grid.length];
        for(int gy=0;gy<gh;gy++)for(int gx=0;gx<gw;gx++){
            float sum=0f,count=0f;
            for(int yy=Math.max(0,gy-1);yy<=Math.min(gh-1,gy+1);yy++)
                for(int xx=Math.max(0,gx-1);xx<=Math.min(gw-1,gx+1);xx++){
                    int k=yy*gw+xx;
                    if(weights[k]>0){sum+=grid[k];count++;}
                }
            light[gy*gw+gx]=count>0?sum/count:0f;
        }
        for(int y=0;y<h;y++){
            bitmap.getPixels(row,0,w,left,top+y,w,1);
            float fy=Math.max(0f,Math.min(gh-1f,y/(float)cell-.5f));
            int y0=(int)fy,y1=Math.min(gh-1,y0+1);float dy=fy-y0;
            for(int x=0;x<w;x++){
                float fx=Math.max(0f,Math.min(gw-1f,x/(float)cell-.5f));
                int x0=(int)fx,x1=Math.min(gw-1,x0+1);float dx=fx-x0;
                float a=light[y0*gw+x0]*(1-dx)+light[y0*gw+x1]*dx;
                float b=light[y1*gw+x0]*(1-dx)+light[y1*gw+x1]*dx;
                float local=a*(1-dy)+b*dy;
                int sample=photo[mirror(y+variant*31,th)*tw+mirror(x+variant*43,tw)];
                row[x]=MossColorGrade.integrateInterior(row[x],row[x],local,MossColorGrade.luma(sample)-mean);
            }
            bitmap.setPixels(row,0,w,left,top+y,w,1);
        }
    }

    // Cached, region-local processing at source resolution. Five scanlines
    // retain unmodified neighbours while writing the result in place.
    // No additional decoded texture or work during draw().
    private static void crispCardAtlas(Bitmap bitmap){
        if(bitmap.getHeight()==2380){
            for(int i=0;i<3;i++)crispRegion(bitmap,0,i*270,720,270);
            for(int i=0;i<4;i++)crispRegion(bitmap,(i%2)*360,810+(i/2)*430,360,430);
            crispRegion(bitmap,0,1670,720,710);
        }else{
            for(int i=0;i<4;i++)crispRegion(bitmap,0,i*300,720,300);
        }
    }

    private static void readCrispRow(Bitmap bitmap,int left,int top,int w,
            int[] pixels,float[] lum,float[] alpha){
        bitmap.getPixels(pixels,0,w,left,top,w,1);
        for(int x=0;x<w;x++){
            lum[x]=MossColorGrade.luma(pixels[x]);
            alpha[x]=MossColorGrade.rimAlphaWeight(pixels[x]);
        }
    }

    private static void crispRegion(Bitmap bitmap,int left,int top,int w,int h){
        int[][] raw=new int[5][w];
        float[][] lum=new float[5][w],alpha=new float[5][w];
        int[] out=new int[w];
        for(int k=0;k<5;k++)readCrispRow(bitmap,left,top+Math.min(h-1,Math.max(0,k-2)),
                w,raw[k],lum[k],alpha[k]);
        for(int y=0;y<h;y++){
            for(int x=0;x<w;x++){
                int c=raw[2][x];
                float center=lum[2][x];
                if(center<=52f||alpha[2][x]<=0f){out[x]=c;continue;}
                float sum=0f,weight=0f;
                for(int yy=1;yy<=3;yy++)for(int xx=-1;xx<=1;xx++){
                    int nx=Math.max(0,Math.min(w-1,x+xx));
                    float a=alpha[yy][nx]*(yy==2?2f:1f)*(xx==0?2f:1f);
                    sum+=a*lum[yy][nx];weight+=a;
                }
                float fine=weight>0f?sum/weight:center;
                int lx=Math.max(0,x-2),rx=Math.min(w-1,x+2);
                float wa=4f*alpha[2][x];
                sum=wa*center;weight=wa;
                sum+=alpha[0][x]*lum[0][x]+alpha[4][x]*lum[4][x]
                        +alpha[2][lx]*lum[2][lx]+alpha[2][rx]*lum[2][rx];
                weight+=alpha[0][x]+alpha[4][x]+alpha[2][lx]+alpha[2][rx];
                float broad=weight>0f?sum/weight:center;
                out[x]=MossColorGrade.enhanceRim(c,fine,broad);
            }
            bitmap.setPixels(out,0,w,left,top+y,w,1);
            if(y+1<h){
                int[] pr=raw[0];float[] lr=lum[0],ar=alpha[0];
                for(int k=0;k<4;k++){raw[k]=raw[k+1];lum[k]=lum[k+1];alpha[k]=alpha[k+1];}
                raw[4]=pr;lum[4]=lr;alpha[4]=ar;
                // The bottom edge repeats the last original row, not a sharpened row.
                readCrispRow(bitmap,left,top+Math.min(h-1,y+3),w,pr,lr,ar);
            }
        }
    }

    private void materialCard(Canvas canvas){
        rect.set(getBounds());
        if(rect.isEmpty())return;
        float w=rect.width(),h=rect.height(),ratio=w/h;
        int insetX,insetY;
        if(cardFormat==1||(cardFormat==0&&ratio<.87f)){
            int v=Math.floorMod(variant,4);
            int x=(v%2)*360,y=810+(v/2)*430;
            region.set(x,y,x+360,y+430);insetX=65;insetY=78;
        }else if(cardFormat==2||ratio<1.6f){
            region.set(0,1670,720,2380);insetX=110;insetY=103;
        }else{
            int y=Math.floorMod(variant,3)*270;
            region.set(0,y,720,y+270);insetX=95;insetY=70;
        }
        // Uniform corner scale in both axes; adapt the center and straight
        // segments independently. A portrait timer never uses a wide card.
        float scale=Math.min(w/region.width(),h/region.height());
        float capX=Math.min(w*.30f,insetX*scale),capY=Math.min(h*.30f,insetY*scale);
        sx[0]=region.left;sx[1]=region.left+insetX;sx[2]=region.right-insetX;sx[3]=region.right;
        sy[0]=region.top;sy[1]=region.top+insetY;sy[2]=region.bottom-insetY;sy[3]=region.bottom;
        dx[0]=rect.left;dx[1]=rect.left+capX;dx[2]=rect.right-capX;dx[3]=rect.right;
        dy[0]=rect.top;dy[1]=rect.top+capY;dy[2]=rect.bottom-capY;dy[3]=rect.bottom;
        imagePaint.setAlpha(255);
        for(int row=0;row<3;row++)for(int col=0;col<3;col++){
            slice.set(sx[col],sy[row],sx[col+1],sy[row+1]);
            dest.set(dx[col],dy[row],dx[col+1],dy[row+1]);
            canvas.drawBitmap(material,slice,dest,imagePaint);
        }
    }

    private void materialControl(Canvas canvas,boolean bright){
        // Crop to the destination aspect, never elongate the photograph.
        int top=bright?0:100;
        float aspect=rect.width()/rect.height();
        int sw=256,sh=100;
        if(aspect>2.56f)sh=Math.max(1,Math.round(sw/aspect));
        else sw=Math.max(1,Math.round(sh*aspect));
        slice.set((256-sw)/2,top+(100-sh)/2,(256+sw)/2,top+(100+sh)/2);
        imagePaint.setAlpha(bright?100:115);
        canvas.drawBitmap(controls,slice,rect,imagePaint);
        // Keep the text contrast of native controls and add a soft light/shadow lip.
        tone.setColor(bright?0x08e9dfc2:0x10202918);
        canvas.drawRect(rect,tone);
    }

    private static synchronized Bitmap organicTexture(Context context){
        if(organicAtlas!=null)return organicAtlas;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        options.inMutable=true;
        Bitmap loaded=BitmapFactory.decodeResource(context.getResources(),R.drawable.moss_organic_cards,options);
        if(loaded!=null&&loaded.getWidth()==720&&loaded.getHeight()==1200){
            gradeInPlace(loaded,MossColorGrade.Surface.CARD);integrateCardAtlas(loaded,texture(context));
            crispCardAtlas(loaded);organicAtlas=loaded;
        }
        else if(loaded!=null)loaded.recycle();
        return organicAtlas;
    }

    private void organicPart(Canvas canvas,int from,int to,float l,float t,float r,float b){
        if(b<=t)return;
        slice.set(0,variant*300+from,720,variant*300+to);
        dest.set(l,t,r,b);
        imagePaint.setAlpha(255);
        canvas.drawBitmap(organic,slice,dest,imagePaint);
    }

    private void organicCard(Canvas canvas){
        rect.set(getBounds());
        if(rect.isEmpty())return;
        float l=rect.left,t=rect.top,r=rect.right,b=rect.bottom,h=rect.height();
        // Keep the irregular photo silhouette and the embedded shadow intact.
        // Three vertical slices preserve the rim size on tall settings cards.
        float cap=Math.min(24*density,h*.30f);
        organicPart(canvas,0,80,l,t,r,t+cap);
        organicPart(canvas,80,224,l,t+cap,r,b-cap);
        organicPart(canvas,224,300,l,b-cap,r,b);

    }

    private static synchronized Bitmap texture(Context context){
        if(photoAtlas!=null)return photoAtlas;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        options.inMutable=true;
        Bitmap loaded=BitmapFactory.decodeResource(context.getResources(),R.drawable.moss_photo_atlas,options);
        if(loaded!=null&&loaded.getWidth()==640&&loaded.getHeight()==640){
            gradeInPlace(loaded,MossColorGrade.Surface.FOREST);photoAtlas=loaded;
        }
        else if(loaded!=null)loaded.recycle();
        return photoAtlas;
    }

    private void part(Canvas canvas,Rect source,float x0,float y0,float x1,float y1,int alpha){
        if(x1<=x0||y1<=y0)return;
        dest.set(x0,y0,x1,y1);
        imagePaint.setAlpha(alpha);
        canvas.drawBitmap(artwork,source,dest,imagePaint);
    }

    private void side(Canvas canvas,Rect source,float x0,float x1,float top,float bottom){
        // Use the photograph at an approximately constant vertical scale even
        // on long detail cards, instead of stretching moss into vertical streaks.
        float span=Math.max(1,96*density);
        for(float y=top;y<bottom;y+=span){
            float next=Math.min(bottom,y+span);
            part(canvas,source,x0,y,x1,next,255);
        }
    }

    @Override public void draw(Canvas canvas){
        if(kind==Kind.CARD && material!=null){
            materialCard(canvas);
            return;
        }
        if(kind==Kind.CARD && organic!=null){
            organicCard(canvas);
            return;
        }
        super.draw(canvas);
        if(artwork==null)return; // safe fallback if Android cannot decode artwork
        rect.set(getBounds());
        if(rect.isEmpty())return;
        float l=rect.left,t=rect.top,r=rect.right,b=rect.bottom,w=rect.width(),h=rect.height();
        int saved=canvas.save();
        clip.reset();
        clip.addRoundRect(rect,Math.min(radius,h/2),Math.min(radius,h/2),Path.Direction.CW);
        canvas.clipPath(clip);
        switch(kind){
            case FOREST:
                part(canvas,FOREST,l,t,r,b,255);
                // A gentle dark veil prevents the background competing with labels.
                tone.setColor(0x101d2617);
                canvas.drawRect(rect,tone);
                break;
            case CARD:
                // Separate the dark reading area from a lush, thick moss lip.
                // Fixed-density rim bands stay legible on both compact and tall cards.
                part(canvas,INTERIOR,l,t,r,b,255);
                float edge=Math.min(13*density,Math.min(w,h)*.22f);
                float top=Math.min(17*density,h*.26f);
                float bottom=Math.min(12*density,h*.22f);
                side(canvas,LEFT,l,l+edge,t,b);
                side(canvas,RIGHT,r-edge,r,t,b);
                part(canvas,TOP,l,t,r,t+top,255);
                part(canvas,BOTTOM,l,b-bottom,r,b,255);
                break;
            case SECONDARY:
                if(controls!=null)materialControl(canvas,false);
                else part(canvas,INTERIOR,l,t,r,b,48);
                break;
            case ACCENT:
                // A light three-dimensional native button, with a restrained
                // photographic highlight. Dark text remains high contrast.
                if(controls!=null)materialControl(canvas,true);
                else {
                    part(canvas,TOP,l,t,r,t+Math.min(4*density,h*.13f),34);
                    part(canvas,INTERIOR,l,t,r,b,16);
                }
                break;
        }
        canvas.restoreToCount(saved);
    }
}
