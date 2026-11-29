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
    private final Bitmap artwork;
    private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF rect=new RectF();
    private final RectF dest=new RectF();
    private final Path clip=new Path();
    private final float radius,density;
    private final Kind kind;

    MossSurface(Context context,int color,float radius,Kind kind){
        super(Orientation.TOP_BOTTOM,kind==Kind.ACCENT
                ?new int[]{0xffe6f4a0,0xffc7e66b,0xff95bc31}
                :new int[]{color,color,0xff0c1707});
        this.radius=radius;
        this.density=context.getResources().getDisplayMetrics().density;
        this.kind=kind;
        setCornerRadius(radius);
        if(kind==Kind.ACCENT)setStroke(Math.max(1,Math.round(density)),0xffd9ec94);
        artwork=texture(context);
    }

    private static synchronized Bitmap texture(Context context){
        if(photoAtlas!=null)return photoAtlas;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap loaded=BitmapFactory.decodeResource(context.getResources(),R.drawable.moss_photo_atlas,options);
        if(loaded!=null&&loaded.getWidth()==640&&loaded.getHeight()==640)photoAtlas=loaded;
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
                part(canvas,INTERIOR,l,t,r,b,150);
                float lip=Math.min(4*density,h*.17f);
                part(canvas,TOP,l,t,r,t+lip,155);
                part(canvas,BOTTOM,l,b-lip,r,b,130);
                break;
            case ACCENT:
                // A light three-dimensional native button, with a restrained
                // photographic highlight. Dark text remains high contrast.
                part(canvas,TOP,l,t,r,t+Math.min(3*density,h*.12f),40);
                break;
        }
        canvas.restoreToCount(saved);
    }
}
