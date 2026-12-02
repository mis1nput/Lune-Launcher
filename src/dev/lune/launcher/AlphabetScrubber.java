package dev.lune.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.HashSet;
import java.util.Set;

/** Vertical A–Z strip on the right edge of the drawer. Drag along it to jump. */
final class AlphabetScrubber extends View {

    interface Listener {
        void onLetter(char letter);
        void onRelease();
    }

    static final String LETTERS = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Set<Character> available = new HashSet<>();
    private Listener listener;
    private int active = -1;
    private int accent = 0xFFB4C6FF, base = 0xFFFFFFFF;

    void setColors(int accent, int base) { this.accent = accent; this.base = base; invalidate(); }

    AlphabetScrubber(Context c) {
        super(c);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
    }

    void setListener(Listener l) { listener = l; }

    void setAvailable(Set<Character> letters) {
        available.clear();
        available.addAll(letters);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int n = LETTERS.length();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        float step = h / n;
        float x = getWidth() / 2f;
        for (int i = 0; i < n; i++) {
            char ch = LETTERS.charAt(i);
            boolean has = available.contains(ch);
            if (i == active) paint.setColor(accent);
            else paint.setColor(LuneTheme.alpha(base, has ? 0xCC : 0x40));
            float y = getPaddingTop() + step * i + step / 2f - (paint.descent() + paint.ascent()) / 2f;
            canvas.drawText(String.valueOf(ch), x, y, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE: {
                getParent().requestDisallowInterceptTouchEvent(true);
                float h = getHeight() - getPaddingTop() - getPaddingBottom();
                int idx = (int) ((e.getY() - getPaddingTop()) / (h / LETTERS.length()));
                idx = Math.max(0, Math.min(LETTERS.length() - 1, idx));
                if (idx != active) {
                    active = idx;
                    char ch = LETTERS.charAt(idx);
                    if (available.contains(ch)) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    }
                    if (listener != null) listener.onLetter(ch);
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = -1;
                invalidate();
                if (listener != null) listener.onRelease();
                return true;
        }
        return super.onTouchEvent(e);
    }
}
