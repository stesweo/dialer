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

    static LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Theme.dp(8);
        return p;
    }

    /**
     * A big, focusable action row: "1  ANSWER". [accent] is its frame and text colour; when the
     * D-pad cursor lands on it, it fills solid with that colour. DPAD_CENTER / Enter clicks it.
     */
    static final class ActionRow extends LinearLayout {
        private final int accent;
        private final TextView label, value;

        ActionRow(Context c, int accent, String number, String title, String val) {
            super(c);
            this.accent = accent;
            setFocusable(true);
            setClickable(true);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Theme.dp(52));
            setPadding(Theme.dp(14), Theme.dp(10), Theme.dp(14), Theme.dp(10));
            label = text(c, (number.isEmpty() ? "" : number + "  ") + title, 22, accent);
            addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            value = text(c, val, 18, accent);
            addView(value);
            paint();
        }

        void setValue(String v) {
            value.setText(v);
        }

        private void paint() {
            boolean f = isFocused();
            setBackground(Theme.shape(f ? accent : Theme.surface, f ? Theme.text : accent, f ? 2.5f : 1, 6));
            label.setTextColor(f ? Theme.onAccent : accent);
            label.setShadowLayer(f ? 0 : Theme.dp(3), 0, 0, (accent & 0x00FFFFFF) | 0x80000000);
            value.setTextColor(f ? Theme.onAccent : accent);
            value.setShadowLayer(f ? 0 : Theme.dp(3), 0, 0, (accent & 0x00FFFFFF) | 0x80000000);
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            paint();
        }
    }
}
