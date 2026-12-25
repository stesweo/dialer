package app.qindialer;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    private Ui() {}

    /** [size] is in reference pixels, see [Theme.px]. */
    static TextView text(Context c, CharSequence s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Theme.textPx(size));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        if (color == Theme.text || color == Theme.hang) Theme.glow(t, color);
        return t;
    }

    static void oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    /**
     * A plain, focusable row of the call screen: "1  Mute        off". No frame; the D-pad
     * cursor is shown by a faint fill. DPAD_CENTER / Enter clicks it.
     */
    static final class ActionRow extends LinearLayout {
        private final TextView value;

        ActionRow(Context c, String number, String title, String val) {
            super(c);
            setFocusable(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Theme.px(56));
            setPadding(Theme.px(16), Theme.px(8), Theme.px(16), Theme.px(8));
            if (!number.isEmpty()) {
                TextView n = text(c, number, 21, Theme.dim);
                addView(n, new LayoutParams(Theme.px(40), ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            addView(text(c, title, 23, Theme.text),
                    new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            value = text(c, val, 20, Theme.dim);
            addView(value);
        }

        void setValue(String v) {
            value.setText(v);
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            setBackgroundColor(gained ? Theme.cardHi : 0);
        }
    }
}
