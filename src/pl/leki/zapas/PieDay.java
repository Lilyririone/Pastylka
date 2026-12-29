package pl.leki.zapas;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.ArrayList;

/** Jeden dzień w kalendarzu: kółko podzielone na dawki. */
class PieDay extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Palette p;
    private final int number;
    private final ArrayList<Book.Entry> entries;
    private final boolean today, runsOut;

    PieDay(Context c, Palette p, Typeface font, int number, ArrayList<Book.Entry> entries, boolean today, boolean runsOut) {
        super(c);
        this.p = p; this.number = number; this.entries = entries; this.today = today; this.runsOut = runsOut;
        paint.setTypeface(font);
        setContentDescription("Dzień " + number);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2 - 3 * d;
        float r = Math.min(w, h - 8 * d) / 2 - 3 * d;
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
        int n = entries.size();
        for (int i = 0; i < n; i++) {
            int s = entries.get(i).status;
            float sweep = 360f / n, gap = n > 1 ? 4 : 0;
            paint.setStrokeWidth(4 * d);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(s == Book.TAKEN ? p.good() : s == Book.SKIPPED ? p.bad() : s == Book.AUTO ? p.auto() : p.tonal);
            canvas.drawArc(oval, -90 + i * sweep + gap / 2, sweep - gap, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        if (today) {
            paint.setColor(p.tonal);
            canvas.drawCircle(cx, cy, r - 4 * d, paint);
        }
        paint.setColor(today ? p.accent : p.text);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(14 * d);
        canvas.drawText(String.valueOf(number), cx, cy - (paint.ascent() + paint.descent()) / 2, paint);
        if (runsOut) {
            paint.setColor(p.bad());
            canvas.drawCircle(cx, h - 4 * d, 3 * d, paint);
        }
    }
}
