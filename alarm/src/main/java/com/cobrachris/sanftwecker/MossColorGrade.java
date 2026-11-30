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
    // Only opaque shadow pixels receive the additional material treatment.
    static int integrateInterior(int source,int graded,float localLight,float photoDetail){
        int alpha=source>>>24;
        if(alpha<160)return graded;
        float y=luma(source);
        float mask=1f-smooth((y-40f)/70f);
        mask*=smooth((alpha-160f)/95f);
        if(mask<=0f)return graded;
        float bounce=Math.max(0f,Math.min(11f,(localLight-y)*.16f));
        float texture=Math.max(-7f,Math.min(7f,photoDetail))*.80f;
        int r=channel((graded>>16&255)+mask*(2f+bounce*.70f+texture*.80f));
        int g=channel((graded>>8&255)+mask*(6f+bounce+texture));
        int b=channel((graded&255)+mask*(1f+bounce*.42f+texture*.56f));
        return (alpha<<24)|(r<<16)|(g<<8)|b;
    }
    static float luma(int c){return .2126f*(c>>16&255)+.7152f*(c>>8&255)+.0722f*(c&255);}
    private static float smooth(float x){x=Math.max(0f,Math.min(1f,x));return x*x*(3f-2f*x);}
    private static int channel(float x){return Math.max(0,Math.min(255,Math.round(x)));}
}
