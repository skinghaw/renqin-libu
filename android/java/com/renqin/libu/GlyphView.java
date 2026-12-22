package com.renqin.libu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small vector-drawn icons (search magnifier, ledger book, person). */
public class GlyphView extends View {
    public static final int SEARCH = 0, BOOK = 1, USER = 2;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int type = SEARCH;
    private int tint = Ui.SECONDARY;

    public GlyphView(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setType(int type) { this.type = type; invalidate(); }
    public void setTint(int color) { this.tint = color; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h) / 24f;
        float ox = (w - 24f * s) / 2f, oy = (h - 24f * s) / 2f;
        canvas.save();
        canvas.translate(ox, oy);
        paint.setColor(tint);
        paint.setStrokeWidth(2f * s);
        if (type == SEARCH) {
            canvas.drawCircle(10.5f * s, 10.5f * s, 5.8f * s, paint);
            canvas.drawLine(15f * s, 15f * s, 20f * s, 20f * s, paint);
        } else if (type == BOOK) {
            rect.set(4.5f * s, 3f * s, 19.5f * s, 21f * s);
            canvas.drawRoundRect(rect, 2.2f * s, 2.2f * s, paint);
            canvas.drawLine(8.5f * s, 3.5f * s, 8.5f * s, 20.5f * s, paint);
            canvas.drawLine(11.5f * s, 8f * s, 16.5f * s, 8f * s, paint);
            canvas.drawLine(11.5f * s, 12f * s, 16.5f * s, 12f * s, paint);
        } else {
            canvas.drawCircle(12f * s, 8f * s, 3.8f * s, paint);
            path.reset();
            path.moveTo(4.5f * s, 20.5f * s);
            path.cubicTo(4.5f * s, 15.5f * s, 19.5f * s, 15.5f * s, 19.5f * s, 20.5f * s);
            canvas.drawPath(path, paint);
        }
        canvas.restore();
    }
}
