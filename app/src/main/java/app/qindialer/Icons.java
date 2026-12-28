package app.qindialer;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

/**
 * Drawn icons that sit in a line of text, taking its size and colour, in place of typed symbols.
 * Put one of the constants in a string and pass it through [of].
 */
final class Icons {
    private Icons() {}

    static final String PLUS = "\uE001", LEFT = "\uE002", RIGHT = "\uE003", DOWN = "\uE004",
            STAR = "\uE005", CHECK = "\uE006", DOT = "\uE007", SWAP = "\uE008", MORE = "\uE009";

    static CharSequence of(CharSequence s) {
        SpannableString out = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '\uE001' || c > '\uE009') continue;
            if (out == null) out = new SpannableString(s);
            out.setSpan(new Icon(c), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out == null ? s : out;
    }

    private static final class Icon extends ReplacementSpan {
        private final char which;

        Icon(char which) {
            this.which = which;
        }

        @Override
        public int getSize(Paint p, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) p.getFontMetricsInt(fm);
            return Math.round(p.getTextSize() * 0.9f);
        }

        @Override
        public void draw(Canvas c, CharSequence text, int start, int end, float x, int top, int y,
                         int bottom, Paint from) {
            float size = from.getTextSize();
            Paint p = new Paint(from);
            p.setAntiAlias(true);
            p.setStrokeWidth(size * 0.1f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);
            // Centred on the middle of the capitals; r is half the icon.
            float cx = x + size * 0.45f, cy = y - size * 0.36f, r = size * 0.34f;
            Path path = new Path();
            switch (which) {
                case '\uE001':
                    c.drawLine(cx - r, cy, cx + r, cy, p);
                    c.drawLine(cx, cy - r, cx, cy + r, p);
                    return;
                case '\uE002':
                case '\uE003': {
                    float way = which == '\uE002' ? -1 : 1;
                    path.moveTo(cx - way * r * 0.4f, cy - r * 0.8f);
                    path.lineTo(cx + way * r * 0.4f, cy);
                    path.lineTo(cx - way * r * 0.4f, cy + r * 0.8f);
                    break;
                }
                case '\uE004':
                    path.moveTo(cx - r * 0.8f, cy - r * 0.4f);
                    path.lineTo(cx, cy + r * 0.4f);
                    path.lineTo(cx + r * 0.8f, cy - r * 0.4f);
                    break;
                case '\uE005':
                    p.setStyle(Paint.Style.FILL_AND_STROKE);
                    for (int i = 0; i < 10; i++) {
                        double a = Math.PI * i / 5 - Math.PI / 2;
                        float rr = i % 2 == 0 ? r * 1.1f : r * 0.5f;
                        float px = cx + (float) Math.cos(a) * rr, py = cy + (float) Math.sin(a) * rr;
                        if (i == 0) path.moveTo(px, py);
                        else path.lineTo(px, py);
                    }
                    path.close();
                    break;
                case '\uE006':
                    path.moveTo(cx - r, cy);
                    path.lineTo(cx - r * 0.3f, cy + r * 0.7f);
                    path.lineTo(cx + r, cy - r * 0.7f);
                    break;
                case '\uE007':
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy, r * 0.45f, p);
                    return;
                case '\uE008':
                    path.moveTo(cx - r, cy - r * 0.5f);
                    path.lineTo(cx + r, cy - r * 0.5f);
                    path.lineTo(cx + r * 0.5f, cy - r);
                    path.moveTo(cx + r, cy + r * 0.5f);
                    path.lineTo(cx - r, cy + r * 0.5f);
                    path.lineTo(cx - r * 0.5f, cy + r);
                    break;
                default:
                    p.setStyle(Paint.Style.FILL);
                    for (int i = -1; i <= 1; i++) c.drawCircle(cx + i * r, cy, r * 0.22f, p);
                    return;
            }
            c.drawPath(path, p);
        }
    }
}
