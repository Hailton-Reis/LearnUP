package br.com.learnup;

import android.content.Context;
import android.graphics.Typeface;

final class StudyTypeface {
    private StudyTypeface() {}

    static Typeface body(Context context, int weight, Typeface fallback) {
        try {
            Typeface font = new Typeface.Builder(context.getAssets(), "fonts/dm_sans.ttf")
                .setFontVariationSettings("'wght' " + weight).build();
            return font == null ? fallback : font;
        } catch (RuntimeException unavailable) {
            return fallback;
        }
    }

    static Typeface title(Context context) {
        try {
            return Typeface.createFromAsset(context.getAssets(), "fonts/instrument_serif.ttf");
        } catch (RuntimeException unavailable) {
            return Typeface.SERIF;
        }
    }
}
