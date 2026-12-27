package app.qindialer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** The menu bar along the bottom: a white icon and name for the open page, grey for the rest. */
final class NavBar extends LinearLayout {
    private static final int OFF = 0xFF7C7C80;
    private final ImageView[] icons;
    private final TextView[] names;

    NavBar(Context c, int[] drawables, String[] labels, Typeface font, IntConsumer pick) {
        super(c);
        setOrientation(VERTICAL);
        float u = c.getResources().getDisplayMetrics().widthPixels / 480f;
        View line = new View(c);
        line.setBackgroundColor(0xFF2A2A2C);
        addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Math.round(u))));
        LinearLayout row = new LinearLayout(c);
        row.setBackgroundColor(0xFF121212);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Math.round(72 * u)));
        icons = new ImageView[labels.length];
        names = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            LinearLayout tab = new LinearLayout(c);
            tab.setOrientation(VERTICAL);
            tab.setGravity(Gravity.CENTER);
            icons[i] = new ImageView(c);
            icons[i].setImageResource(drawables[i]);
            tab.addView(icons[i], new LayoutParams(Math.round(32 * u), Math.round(30 * u)));
            names[i] = new TextView(c);
            names[i].setText(labels[i]);
            names[i].setTypeface(font);
            names[i].setSingleLine(true);
            names[i].setIncludeFontPadding(false);
            names[i].setGravity(Gravity.CENTER);
            names[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, (labels.length > 4 ? 12.5f : 14f) * u);
            names[i].setPadding(0, Math.round(6 * u), 0, 0);
            tab.addView(names[i]);
            tab.setFocusable(false);
            tab.setOnClickListener(v -> pick.accept(index));
            row.addView(tab, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
        select(0);
    }

    void select(int which) {
        for (int i = 0; i < icons.length; i++) {
            int color = i == which ? 0xFFFFFFFF : OFF;
            icons[i].setImageTintList(ColorStateList.valueOf(color));
            names[i].setTextColor(color);
        }
    }
}
