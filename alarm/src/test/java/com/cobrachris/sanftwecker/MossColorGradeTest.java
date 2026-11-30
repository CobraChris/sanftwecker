package com.cobrachris.sanftwecker;
import org.junit.Test;
import static org.junit.Assert.*;
public class MossColorGradeTest {
    private int r(int c){return c>>16&255;}
    private int g(int c){return c>>8&255;}
    private int b(int c){return c&255;}
    private int spread(int c){return Math.max(r(c),Math.max(g(c),b(c)))-Math.min(r(c),Math.min(g(c),b(c)));}
    @Test public void shadowsAreForestGreenAndPhotoDetailRemains(){
        int dark=MossColorGrade.apply(0xff000000,MossColorGrade.Surface.CARD);
        assertTrue(r(dark)>=20&&g(dark)>=30&&g(dark)>r(dark)&&g(dark)>b(dark));
        int next=MossColorGrade.apply(0xff10190b,MossColorGrade.Surface.CARD);
        assertTrue(g(next)>g(dark));
    }
    @Test public void neonIsMutedAndTransparencyPreserved(){
        for(MossColorGrade.Surface s:MossColorGrade.Surface.values()){
            int before=0x9ab5ef36,after=MossColorGrade.apply(before,s);
            assertEquals(0x9a,after>>>24);
            assertTrue(spread(after)<spread(before));
            assertTrue(g(after)<g(before));
            assertEquals(0x00336611,MossColorGrade.apply(0x00336611,s));
        }
    }
    @Test public void integratedShadowsHaveSubtlePhotographicVariation(){
        int base=MossColorGrade.apply(0xff0a1508,MossColorGrade.Surface.CARD);
        int a=MossColorGrade.integrateInterior(base,base,60,-5);
        int b=MossColorGrade.integrateInterior(base,base,60,5);
        assertTrue(g(b)>g(a));
        assertTrue(g(b)>g(base));
        assertTrue(g(b)-g(base)<=23);
        assertEquals(255,b>>>24);
        int rim=MossColorGrade.apply(0xff8bc955,MossColorGrade.Surface.CARD);
        assertEquals(rim,MossColorGrade.integrateInterior(rim,rim,200,7));
        assertEquals(0x00336611,MossColorGrade.integrateInterior(0x00336611,0x00336611,200,7));
        int edge=0x80334411;
        assertEquals(edge,MossColorGrade.integrateInterior(edge,edge,200,7));
    }
}
