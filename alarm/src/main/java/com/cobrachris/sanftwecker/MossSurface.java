package com.cobrachris.sanftwecker;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import java.util.Random;

/** Static, deterministic procedural moss. One shared 256 KiB tile, no images or animation.
 * Keep the center dark and the bright organic texture near the rounded card edges. */
final class MossSurface extends GradientDrawable {
    private static Bitmap tile;
    private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final float radius, density;
    private final boolean edge, bright;
    MossSurface(int color,float radius,float density,boolean edge,boolean bright) {
        super(Orientation.TL_BR, new int[]{
                mix(color,0xff839c2e,bright?.23f:.13f),color,
                mix(color,0xff071005,bright?.10f:.28f)});
        this.radius=radius; this.density=density; this.edge=edge; this.bright=bright;
        setCornerRadius(radius);
        BitmapShader shader = new BitmapShader(texture(),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        Matrix matrix = new Matrix(); matrix.setScale(density,density); shader.setLocalMatrix(matrix);
        grain.setShader(shader);
        rim.setStyle(Paint.Style.STROKE);
    }
    private static int mix(int a,int b,float f){
        return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),
                (int)(Color.green(a)*(1-f)+Color.green(b)*f),
                (int)(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    private static synchronized Bitmap texture() {
        if(tile!=null)return tile;
        Bitmap image=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(image);
        Random random=new Random(5829L);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        // Layer soft irregular clusters with fine, branching tuft highlights.
        for(int i=0;i<7000;i++){
            float x=random.nextFloat()*256,y=random.nextFloat()*256;
            float patch=(float)(.5+.25*Math.sin(x*.067+y*.039)+.20*Math.cos(y*.11-x*.04));
            int alpha=15+random.nextInt(95);
            int green=65+(int)(patch*90)+random.nextInt(37);
            p.setColor(Color.argb(alpha,green/2,green,Math.max(14,green/5)));
            c.drawCircle(x,y,.4f+random.nextFloat()*2.2f,p);
            if(i%4==0){
                p.setColor(Color.argb(110,156,187,67));
                p.setStrokeWidth(.55f);
                c.drawLine(x,y,x+random.nextFloat()*3-1.5f,y-1-random.nextFloat()*3,p);
            }
        }
        tile=image;
        return tile;
    }
    @Override public void draw(Canvas canvas) {
        super.draw(canvas);
        rect.set(getBounds());
        if(rect.isEmpty())return;
        int saved=canvas.save();
        clip.reset();clip.addRoundRect(rect,radius,radius,Path.Direction.CW);
        canvas.clipPath(clip);
        grain.setStyle(Paint.Style.FILL);grain.setAlpha(bright?27:42);
        canvas.drawRect(rect,grain);
        if(edge){
            float w=Math.max(1f,3.8f*density);
            rect.inset(w/2,w/2);
            grain.setStyle(Paint.Style.STROKE);grain.setStrokeWidth(w);
            grain.setAlpha(bright?75:210);
            canvas.drawRoundRect(rect,Math.max(0,radius-w/2),Math.max(0,radius-w/2),grain);
            rim.setColor(bright?0x55edf7a2:0x507c9d32);rim.setStrokeWidth(density);
            canvas.drawRoundRect(rect,Math.max(0,radius-w/2),Math.max(0,radius-w/2),rim);
        }
        canvas.restoreToCount(saved);
    }
}
