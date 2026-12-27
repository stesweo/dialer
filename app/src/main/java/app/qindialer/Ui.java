package app.qindialer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.ImageView;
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
        t.setTypeface(Theme.bold);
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
     * A round button of the call screen with its name underneath. The one under the D-pad cursor
     * sits on a grey card.
     */
    static final class RoundButton extends LinearLayout {
        private final ImageView icon;
        private final TextView name;
        private final GradientDrawable circle = new GradientDrawable();
        private final int fill;             // 0: a grey button, else its own colour

        RoundButton(Context c, int drawable, String num, String title, int fill) {
            super(c);
            this.fill = fill;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setFocusable(true);
            // Keeps the cursor after a touch, so answering never takes two presses.
            setFocusableInTouchMode(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setPadding(Theme.px(4), Theme.px(8), Theme.px(4), Theme.px(7));
            circle.setShape(GradientDrawable.OVAL);
            icon = new ImageView(c);
            icon.setBackground(circle);
            icon.setImageResource(drawable);
            int pad = Theme.px(22);
            icon.setPadding(pad, pad, pad, pad);
            addView(icon, new LayoutParams(Theme.px(80), Theme.px(80)));
            name = text(c, num.isEmpty() ? title : num + "  " + title, 15, Theme.text);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, Theme.px(7), 0, 0);
            oneLine(name);
            addView(name, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            setOn(false);
        }

        /** A switch that is on shows as a white circle. */
        void setOn(boolean on) {
            circle.setColor(fill != 0 ? fill : on ? Theme.text : Theme.cardHi);
            icon.setImageTintList(ColorStateList.valueOf(fill == 0 && on ? Theme.onAccent : Theme.text));
        }

        /** A tap works first time, even when the cursor was elsewhere. */
        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean elsewhere = !isFocused();
            boolean handled = super.onTouchEvent(e);
            if (elsewhere && e.getActionMasked() == MotionEvent.ACTION_UP && isPressed()) performClick();
            return handled;
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            setBackground(gained ? new Frame(0x66909098, 0, 0, Theme.px(24)) : null);
        }
    }

    /**
     * A plain row of the call screen: "1  Mute        off". No frame or bar: the option under
     * the D-pad cursor sits on grey. DPAD_CENTER / Enter clicks it.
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
            // Room around each word.
            number = num.isEmpty() ? null : part(c, num, Theme.dim);
            if (number != null) addView(number, new LayoutParams(Theme.px(46), ViewGroup.LayoutParams.WRAP_CONTENT));
            label = part(c, title, Theme.text);
            addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            value = part(c, val, Theme.dim);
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

        /** The selected option sits on grey; its text stays as it is. */
        private void paint(boolean on) {
            setBackground(on ? Theme.shape(Theme.cardHi, Theme.text, 0, 8) : null);
            if (label != null) label.setTextColor(accent != 0 ? accent : Theme.text);
            if (number != null) number.setTextColor(on ? Theme.text : Theme.dim);
            if (value != null) value.setTextColor(on ? Theme.text : Theme.dim);
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            paint(gained);
        }
    }
}
