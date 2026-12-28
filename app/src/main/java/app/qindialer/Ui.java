package app.qindialer;

import android.content.Context;
import android.graphics.Rect;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    private Ui() {}

    /** [size] is in reference pixels, see [Theme.px]. */
    static TextView text(Context c, CharSequence s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(Icons.of(s));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Theme.textPx(size));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(size >= 24 ? Theme.bold : Theme.regular);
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
     * A plain row of the call screen: "1  Mute        off". No frame or bar: the option under
     * the D-pad cursor glows. DPAD_CENTER / Enter clicks it.
     */
    static final class ActionRow extends LinearLayout {
        private final TextView number, label, value;
        private int accent;         // 0: the usual teal

        ActionRow(Context c, String num, String title, String val) {
            super(c);
            setFocusable(true);
            // Holds the cursor even after the screen was touched; otherwise the first key press
            // is spent bringing it back, and answering a call takes two.
            setFocusableInTouchMode(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setClipChildren(false);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Theme.px(56));
            setPadding(Theme.px(8), 0, Theme.px(8), 0);
            // The padding around each word is room for its glow.
            number = num.isEmpty() ? null : part(c, num, Theme.faint);
            if (number != null) addView(number, new LayoutParams(Theme.px(46), ViewGroup.LayoutParams.WRAP_CONTENT));
            label = part(c, title, Theme.text);
            addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            value = part(c, val, Theme.faint);
            addView(value);
            paint(false);
        }

        private static TextView part(Context c, String s, int color) {
            TextView t = text(c, s, 27, color);
            t.setTypeface(Theme.regular);
            t.setPadding(Theme.px(12), Theme.px(12), s.isEmpty() ? 0 : Theme.px(12), Theme.px(12));
            return t;
        }

        /** A tap still works first time: Android would spend it on moving the focus here. */
        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean elsewhere = !isFocused();
            boolean handled = super.onTouchEvent(e);
            // Still pressed after lifting: a tap, not a scroll or a slide off the row.
            if (elsewhere && e.getActionMasked() == MotionEvent.ACTION_UP && isPressed()) performClick();
            return handled;
        }

        void setValue(String v) {
            value.setText(v);
            value.setPadding(Theme.px(12), Theme.px(12), v.isEmpty() ? 0 : Theme.px(12), Theme.px(12));
        }

        /** Gives the option its own colour, for Answer and Reject. */
        void setAccent(int color) {
            accent = color;
            paint(isFocused());
        }

        private void paint(boolean on) {
            for (TextView t : new TextView[]{number, label, value}) {
                if (t == null) continue;
                // No bar behind the cursor: the text of the chosen option glows.
                int lit = accent != 0 && t == label ? accent : Theme.bright;
                int idle = t == label ? (accent != 0 ? accent : Theme.dim) : Theme.faint;
                t.setTextColor(on ? lit : idle);
                t.setShadowLayer(on ? Theme.px(14) : 0, 0, 0, lit);
            }
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            paint(gained);
        }
    }
}
