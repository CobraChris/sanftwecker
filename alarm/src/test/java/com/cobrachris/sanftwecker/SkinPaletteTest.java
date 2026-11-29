package com.cobrachris.sanftwecker;
import org.junit.Test;
import static org.junit.Assert.*;
public class SkinPaletteTest {
    @Test public void stableOriginalAndUnknownFallback(){
        assertSame(SkinPalette.ORIGINAL,SkinPalette.fromId(null));
        assertSame(SkinPalette.ORIGINAL,SkinPalette.fromId("future"));
        assertSame(SkinPalette.ORIGINAL,SkinPalette.fromId("original"));
        assertSame(SkinPalette.MOSS,SkinPalette.fromId("moss"));
        assertEquals(0xff131418,SkinPalette.ORIGINAL.bg);
        assertEquals(0xff1f1e26,SkinPalette.ORIGINAL.card);
        assertEquals(0xff2a2b36,SkinPalette.ORIGINAL.card2);
        assertEquals(0xffecedf9,SkinPalette.ORIGINAL.text);
        assertEquals(0xffa7aec3,SkinPalette.ORIGINAL.muted);
        assertEquals(0xff9bc0ff,SkinPalette.ORIGINAL.accent);
        assertEquals(0xff2d5891,SkinPalette.ORIGINAL.accentDark);
        assertEquals(0xff4d5266,SkinPalette.ORIGINAL.outline);
    }
    private static double channel(int v){double s=v/255.0;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
    private static double l(int c){return .2126*channel(c>>16&255)+.7152*channel(c>>8&255)+.0722*channel(c&255);}
    private static double ratio(int a,int b){return (Math.max(l(a),l(b))+.05)/(Math.min(l(a),l(b))+.05);}
    @Test public void baseMossColorsMeetNormalTextContrast(){
        SkinPalette m=SkinPalette.MOSS;
        for(int surface:new int[]{m.bg,m.card,m.card2}){
            assertTrue(ratio(m.text,surface)>=4.5);
            assertTrue(ratio(m.muted,surface)>=4.5);
            assertTrue(ratio(m.accent,surface)>=4.5);
        }
        assertTrue(ratio(m.bg,m.accent)>=4.5);
    }
}
