package com.cobrachris.sanftwecker;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Small reusable dark UI kit; no external UI dependency or copied artwork. */
public final class UiKit {
    // UI-thread appearance only. Original values remain exact.
    private static SkinPalette palette=SkinPalette.ORIGINAL;
    private static int nextMossCard;
    public static int BG=palette.bg, CARD=palette.card, CARD_2=palette.card2,
            TEXT=palette.text, MUTED=palette.muted, BLUE=palette.accent,
            BLUE_DARK=palette.accentDark, OUTLINE=palette.outline;
    private static final String SKIN_PREFS="appearance_only_v1";
    public static SkinPalette selectedSkin(Activity c) {
        return SkinPalette.fromId(c.getSharedPreferences(SKIN_PREFS,0).getString("skin","original"));
    }
    public static void selectSkin(Activity c,SkinPalette skin) {
        c.getSharedPreferences(SKIN_PREFS,0).edit().putString("skin",skin.id).apply();
    }
    private static void loadSkin(Activity c) {
        palette=selectedSkin(c);
        BG=palette.bg; CARD=palette.card; CARD_2=palette.card2; TEXT=palette.text;
        MUTED=palette.muted; BLUE=palette.accent; BLUE_DARK=palette.accentDark; OUTLINE=palette.outline;
    }
    public static boolean isMoss(){return palette==SkinPalette.MOSS;}
    public static void background(Activity c,View view) {
        if(isMoss())view.setBackground(new MossSurface(c,BG,0,MossSurface.Kind.FOREST));
        else view.setBackgroundColor(BG);
    }
    public static void showAppearance(Activity c) {
        SkinPalette[] choices={SkinPalette.ORIGINAL,SkinPalette.MOSS};
        String[] names={"Original – bisheriges Design","Moos – natürliche Fototexturen"};
        new android.app.AlertDialog.Builder(c).setTitle("Erscheinungsbild")
                .setSingleChoiceItems(names,selectedSkin(c)==SkinPalette.MOSS?1:0,(dialog,index)->{
                    dialog.dismiss();
                    if(selectedSkin(c)!=choices[index]){
                        selectSkin(c,choices[index]);
                        c.recreate();
                    }
                }).setNegativeButton("Abbrechen",null).show();
    }

    private UiKit() { }

    public static int dp(Activity c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    public static void window(Activity c) {
        loadSkin(c);
        nextMossCard=0;
        c.getWindow().setStatusBarColor(BG);
        c.getWindow().setNavigationBarColor(BG);
        c.getWindow().getDecorView().setSystemUiVisibility(0);
        // Android 15+ enforces edge-to-edge for targetSdk 35. Apply the
        // real device system/cutout/keyboard insets to the Activity content
        // rather than hard-coding status or navigation bar heights.
        WindowCompat.setDecorFitsSystemWindows(c.getWindow(), false);
        View content=c.findViewById(android.R.id.content);
        if(isMoss())content.setBackgroundColor(BG);
        ViewCompat.setOnApplyWindowInsetsListener(content,(view,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    |WindowInsetsCompat.Type.displayCutout());
            Insets keyboard=insets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard.bottom));
            return insets;
        });
        ViewCompat.requestApplyInsets(content);
    }

    public static GradientDrawable shape(int color, Activity c, int radius) {
        if(isMoss() && (color==CARD || color==CARD_2 || color==BLUE))
            return new MossSurface(c,color,dp(c,radius),color==BLUE
                    ?MossSurface.Kind.ACCENT:color==CARD?MossSurface.Kind.CARD:MossSurface.Kind.SECONDARY);
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    public static LinearLayout column(Activity c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Activity c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout card(Activity c) {
        LinearLayout card = column(c);
        card.setBackground(shape(CARD, c, 22));
        card.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 20));
        if(isMoss()){
            mossVariant(card,nextMossCard++);
            card.setPadding(dp(c,22),dp(c,18),dp(c,22),dp(c,20));
        }
        return card;
    }

    public static void mossVariant(View card,int stableId){
        if(isMoss()&&card.getBackground() instanceof MossSurface)
            ((MossSurface)card.getBackground()).setVariant(stableId);
    }

    public static void mossCardFormat(View card,int format,int stableId){
        if(isMoss()&&card.getBackground() instanceof MossSurface){
            MossSurface surface=(MossSurface)card.getBackground();
            surface.setCardFormat(format);
            surface.setVariant(stableId);
        }
    }

    public static void mossButtonGap(Activity c,LinearLayout parent,Button button){
        if(isMoss()){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
            p.topMargin=dp(c,5);
            button.setLayoutParams(p);
        }
    }

    public static void placeCard(Activity c, LinearLayout parent, View card) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(c, 12);
        parent.addView(card, p);
    }

    public static TextView label(Activity c, String text, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    public static TextView heading(Activity c, String value) {
        TextView t = label(c, value, 20, TEXT);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    public static Button button(Activity c, String value, boolean primary) {
        Button b = new Button(c);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextColor(primary ? BG : TEXT);
        b.setTextSize(16);
        b.setBackground(shape(primary ? BLUE : CARD_2, c, isMoss()?26:16));
        b.setMinHeight(dp(c, 52));
        return b;
    }

    public static TextView action(Activity c, String text) {
        TextView t = label(c, text, 19, BLUE);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(c, 48));
        t.setMinHeight(dp(c, 48));
        t.setContentDescription(text);
        return t;
    }

    public static TextView chip(Activity c, String value, boolean selected) {
        TextView t = label(c, value, 14, selected ? BG : MUTED);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setBackground(shape(selected ? BLUE : CARD_2, c, isMoss()?18:12));
        t.setMinHeight(dp(c, 38));
        t.setMinWidth(dp(c, 36));
        return t;
    }

    public static void setChip(Activity c, TextView t, boolean selected) {
        t.setTextColor(selected ? BG : MUTED);
        t.setBackground(shape(selected ? BLUE : CARD_2, c, isMoss()?18:12));
    }

    public static Switch toggle(Activity c) {
        Switch s = new Switch(c);
        s.setMinHeight(dp(c, 48));
        s.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
                new int[]{BLUE, MUTED}));
        s.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
                new int[]{BLUE_DARK, OUTLINE}));
        if(isMoss()){
            s.setThumbTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
                    new int[]{0xfff3f6d5,0xffb8c0ae}));
            s.setTrackTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
                    new int[]{0xff91b738,0xff45503b}));
        }
        return s;
    }

    public static SeekBar seek(Activity c, int max) {
        SeekBar b = new SeekBar(c);
        b.setMax(max);
        b.setMinHeight(dp(c, 42));
        b.setProgressTintList(ColorStateList.valueOf(BLUE));
        b.setThumbTintList(ColorStateList.valueOf(BLUE));
        return b;
    }

    public static View separator(Activity c) {
        View v = new View(c);
        v.setBackgroundColor(OUTLINE);
        return v;
    }

    public static LinearLayout mainColumn(Activity c) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 92));
        // In Moos the photograph belongs to the viewport, not a long scrolling column.
        if(isMoss())l.setBackgroundColor(Color.TRANSPARENT);
        else background(c,l);
        return l;
    }

    public static ScrollView scroll(Activity c, LinearLayout column) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        background(c,s);
        s.addView(column);
        return s;
    }

    public static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }
}
