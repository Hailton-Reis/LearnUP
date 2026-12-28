package br.com.learnup;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

abstract class ClassicScreen extends Activity {
    private static final int PAPER = 0xFFF4F6EF;
    private static final int INK = 0xFF132E28;
    private static final int MUTED = 0xFF435E54;
    private static final int WHITE = 0xFFFEFFFA;
    private static final int SOFT = 0xFFE1EFE4;
    private static final int ERROR_SURFACE = 0xFFFCECE3;
    private Typeface body;
    private Typeface title;

    final LinearLayout page() {
        if (body == null) {
            body = Typeface.createFromAsset(getAssets(), "fonts/dm_sans.ttf");
            title = Typeface.createFromAsset(getAssets(), "fonts/instrument_serif.ttf");
        }
        LinearLayout root = column();
        root.setBackgroundColor(PAPER);
        LinearLayout header = new LinearLayout(this);
        header.setPadding(dp(20), dp(7), dp(12), dp(7));
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.learnup_brand);
        logo.setBackground(shape(INK, 12));
        logo.setClipToOutline(true);
        header.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView brand = new TextView(this);
        brand.setText(R.string.app_name);
        brand.setTextColor(INK);
        brand.setTextSize(23);
        brand.setTypeface(body, Typeface.BOLD);
        var brandSpace = new LinearLayout.LayoutParams(0, -2, 1);
        brandSpace.leftMargin = dp(10);
        header.addView(brand, brandSpace);
        Button back = button(getString(R.string.back), this::onBackPressed, false);
        header.addView(back, new LinearLayout.LayoutParams(-2, -2));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = column();
        content.setPadding(dp(20), dp(8), dp(20), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        return content;
    }

    final void heading(LinearLayout target, String value, int size) {
        var text = paragraph(target, value, size, false);
        text.setTextColor(INK);
        text.setTypeface(title);
    }

    final TextView paragraph(LinearLayout target, String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(bold ? INK : MUTED);
        text.setTextSize(size);
        text.setTypeface(body, bold ? Typeface.BOLD : Typeface.NORMAL);
        text.setLineSpacing(dp(3), 1f);
        target.addView(text, new LinearLayout.LayoutParams(-1, -2));
        return text;
    }

    final LinearLayout card(LinearLayout target, boolean warning) {
        LinearLayout card = column();
        card.setPadding(dp(17), dp(16), dp(17), dp(16));
        card.setBackground(shape(warning ? ERROR_SURFACE : WHITE, 20));
        var lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        target.addView(card, lp);
        return card;
    }

    final Button action(LinearLayout target, String label, Runnable run, boolean primary) {
        Button view = button(label, run, primary);
        var lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        target.addView(view, lp);
        return view;
    }

    private Button button(String label, Runnable run, boolean primary) {
        Button view = new Button(this);
        view.setText(label);
        view.setTextSize(15);
        view.setTextColor(primary ? WHITE : INK);
        view.setTypeface(body, Typeface.BOLD);
        view.setAllCaps(false);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setStateListAnimator(null);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
            shape(primary ? INK : SOFT, 14), null));
        view.setOnClickListener(v -> run.run());
        return view;
    }

    final LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    final int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
}
