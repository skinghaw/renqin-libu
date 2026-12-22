package com.renqin.libu;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/** ImageView with pinch zoom, pan and double-tap zoom. */
public class TouchImageView extends ImageView {
    private final Matrix matrix = new Matrix();
    private final Matrix baseMatrix = new Matrix();
    private float baseScale = 1f;
    private boolean configured = false;
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    public TouchImageView(Context c) {
        super(c);
        init(c);
    }

    public TouchImageView(Context c, AttributeSet a) {
        super(c, a);
        init(c);
    }

    private void init(Context c) {
        setScaleType(ScaleType.MATRIX);
        setClickable(true);
        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                float factor = detector.getScaleFactor();
                factor = Math.max(0.85f, Math.min(factor, 1.15f));
                matrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                fixBounds();
                setImageMatrix(matrix);
                return true;
            }
        });
        gestureDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (scaleDetector.isInProgress()) return false;
                matrix.postTranslate(-dx, -dy);
                fixBounds();
                setImageMatrix(matrix);
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                float[] v = new float[9];
                matrix.getValues(v);
                float cur = v[Matrix.MSCALE_X];
                if (cur <= baseScale * 1.25f) {
                    matrix.postScale(2.3f, 2.3f, e.getX(), e.getY());
                } else {
                    matrix.set(baseMatrix);
                }
                fixBounds();
                setImageMatrix(matrix);
                return true;
            }
            @Override public boolean onDown(MotionEvent e) { return true; }
        });
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        configure();
    }

    @Override public void setImageDrawable(Drawable d) {
        super.setImageDrawable(d);
        configured = false;
        configure();
    }

    private void configure() {
        if (configured) return;
        Drawable d = getDrawable();
        if (d == null || getWidth() <= 0 || getHeight() <= 0) return;
        float dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) return;
        float sx = getWidth() / dw, sy = getHeight() / dh;
        float scale = Math.min(sx, sy);
        float dx = (getWidth() - dw * scale) / 2f;
        float dy = (getHeight() - dh * scale) / 2f;
        baseMatrix.reset();
        baseMatrix.postScale(scale, scale);
        baseMatrix.postTranslate(dx, dy);
        matrix.set(baseMatrix);
        baseScale = scale;
        setImageMatrix(matrix);
        configured = true;
    }

    private void fixBounds() {
        Drawable d = getDrawable();
        if (d == null) return;
        float dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) return;
        RectF rect = new RectF(0, 0, dw, dh);
        matrix.mapRect(rect);
        float dx = 0, dy = 0;
        float w = getWidth(), h = getHeight();
        if (rect.width() <= w) dx = w / 2f - rect.centerX();
        else if (rect.left > 0) dx = -rect.left;
        else if (rect.right < w) dx = w - rect.right;
        if (rect.height() <= h) dy = h / 2f - rect.centerY();
        else if (rect.top > 0) dy = -rect.top;
        else if (rect.bottom < h) dy = h - rect.bottom;
        if (dx != 0 || dy != 0) matrix.postTranslate(dx, dy);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        return true;
    }
}
