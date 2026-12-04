package com.cobrachris.sanftwecker;

/** Static color grading for photographic Moos surfaces, independent of Android.
 * Preserve alpha and fine photo detail. Lift the deepest shadows towards forest
 * green, compress the bright greens and mix towards warm neutral luminance.
 */
final class MossColorGrade {
    enum Surface { CARD, FOREST, CONTROL }
    private MossColorGrade(){}
    static int apply(int argb,Surface surface){
        int alpha=argb>>>24;
        if(alpha==0)return argb;
        int r=(argb>>>16)&255,g=(argb>>>8)&255,b=argb&255;
        float y=.2126f*r+.7152f*g+.0722f*b;
        float saturation=surface==Surface.CONTROL?.48f:surface==Surface.FOREST?.66f:.58f;
        float gain=surface==Surface.CONTROL?.87f:surface==Surface.FOREST?.88f:.82f;
        float q=Math.max(0f,1f-y/100f);
        float shadow=q*q*(3f-2f*q);
        // Shadows lift smoothly, not through a threshold or rectangular overlay.
        // Fine photographic variation stays present even in the dark interior.
        float lift=surface==Surface.CARD?1f:surface==Surface.FOREST?.42f:.30f;
        int rr=channel(gain*(y+(r-y)*saturation)+5f+25f*shadow*lift);
        int gg=channel(gain*(y+(g-y)*saturation)+3f+33f*shadow*lift);
        int bb=channel(gain*(y+(b-y)*saturation)+9f+16f*shadow*lift);
        return (alpha<<24)|(rr<<16)|(gg<<8)|bb;
    }
    private static int channel(float x){return Math.max(0,Math.min(255,Math.round(x)));}
}
