package com.renqin.libu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import java.util.HashSet;
import java.util.Set;

/** Apple-style right-edge A–Z quick index: tap or slide to filter by pinyin initial. */
public class AlphaIndexBar extends View {
    public static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ#";

    public interface OnLetterListener {
        void onLetter(String letter);
        void onRelease();
    }

    private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Set<String> available = new HashSet<>();
    private OnLetterListener listener;
    private int activeIndex = -1;
    private int lastTouchIndex = -1;
    private final int widthPx;
    private final float cellTextSize;

    public AlphaIndexBar(Context c) {
        super(c);
        widthPx = Ui.dp(c, 26);
        cellTextSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 9.5f, c.getResources().getDisplayMetrics());
        letterPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        letterPaint.setTextAlign(Paint.Align.CENTER);
        letterPaint.setTextSize(cellTextSize);
        letterPaint.setColor(Ui.SECONDARY);
        activeBg.setColor(Ui.BLUE);
        activeText.setColor(Color.WHITE);
        activeText.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        activeText.setTextAlign(Paint.Align.CENTER);
        activeText.setTextSize(cellTextSize);
        setContentDescription("A 到 Z 拼音首字母筛选");
    }

    public void setOnLetterListener(OnLetterListener l) { listener = l; }

    public void setAvailableLetters(Set<String> letters) {
        available.clear();
        if (letters != null) available.addAll(letters);
        invalidate();
    }

    public void setActiveLetter(String letter) {
        activeIndex = letter == null ? -1 : LETTERS.indexOf(letter);
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int wMode = MeasureSpec.getMode(widthMeasureSpec);
        int w = (wMode == MeasureSpec.EXACTLY) ? MeasureSpec.getSize(widthMeasureSpec) : widthPx;
        setMeasuredDimension(w, h);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int h = getHeight();
        int w = getWidth();
        if (h <= 0 || w <= 0) return;
        float cell = h / (float) LETTERS.length();
        float cx = w / 2f;
        float radius = Math.min(cell * 0.43f, w * 0.43f);
        for (int i = 0; i < LETTERS.length(); i++) {
            String ch = String.valueOf(LETTERS.charAt(i));
            float cy = cell * i + cell / 2f;
            boolean active = (i == activeIndex);
            if (active) canvas.drawCircle(cx, cy, radius, activeBg);
            Paint tp = active ? activeText : letterPaint;
            if (!active) {
                boolean has = available.isEmpty() || available.contains(ch);
                tp.setColor(has ? Ui.SECONDARY : 0xFFC7C7CC);
                tp.setTypeface(Typeface.create("sans-serif", has ? Typeface.BOLD : Typeface.NORMAL));
            }
            float baseline = cy - (tp.descent() + tp.ascent()) / 2f;
            canvas.drawText(ch, cx, baseline, tp);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            float y = e.getY();
            int h = getHeight();
            int idx = h <= 0 ? 0 : (int) (y / (float) h * LETTERS.length());
            if (idx < 0) idx = 0;
            if (idx >= LETTERS.length()) idx = LETTERS.length() - 1;
            if (idx != lastTouchIndex) {
                lastTouchIndex = idx;
                activeIndex = idx;
                invalidate();
                if (listener != null) listener.onLetter(String.valueOf(LETTERS.charAt(idx)));
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            lastTouchIndex = -1;
            if (listener != null) listener.onRelease();
            return true;
        }
        return super.onTouchEvent(e);
    }
}
