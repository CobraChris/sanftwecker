package com.cobrachris.sanftwecker;

/** Immutable appearance tokens; IDs are stable and never part of alarm data. */
public final class SkinPalette {
    public static final SkinPalette ORIGINAL = new SkinPalette("original", "Original",
            0xff131418,0xff1f1e26,0xff2a2b36,0xffecedf9,0xffa7aec3,0xff9bc0ff,0xff2d5891,0xff4d5266);
    public static final SkinPalette MOSS = new SkinPalette("moss", "Moos",
            0xff101b0b,0xff203416,0xff304820,0xfff7f1dc,0xffdce6c9,0xffc6e477,0xff526c26,0xff6a8846);
    public final String id, label;
    public final int bg, card, card2, text, muted, accent, accentDark, outline;
    private SkinPalette(String id,String label,int bg,int card,int card2,int text,int muted,
                        int accent,int accentDark,int outline) {
        this.id=id; this.label=label; this.bg=bg; this.card=card; this.card2=card2;
        this.text=text; this.muted=muted; this.accent=accent;
        this.accentDark=accentDark; this.outline=outline;
    }
    public static SkinPalette fromId(String id) { return MOSS.id.equals(id)?MOSS:ORIGINAL; }
}
