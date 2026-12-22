package com.renqin.libu;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Apple HIG-style 52x32 toggle switch (green when on, white knob, short slide animation). */
public class IosSwitch extends View {
    public interface OnCheckedChangeListener { void onCheckedChanged(boolean checked); }

    private boolean checked;
    private String label = "隐私模式";
    private float anim = 0f;
    private ValueAnimator animator;
    private OnCheckedChangeListener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();

    public IosSwitch(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        knobPaint.setColor(Color.WHITE);
        knobPaint.setShadowLayer(Ui.dp(c, 1.5f), 0, Ui.dp(c, 1f), 0x40000000);
        updateContentDescription();
    }

    public void setChecked(boolean value) {
        checked = value;
        anim = value ? 1f : 0f;
        updateContentDescription();
        invalidate();
    }

    public boolean isChecked() { return checked; }

    /** Sets the accessibility label, e.g. "隐私模式" / "代登". */
    public void setLabel(String label) {
        this.label = label == null ? "" : label;
        updateContentDescription();
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) { listener = l; }

    private void updateContentDescription() {
        setContentDescription(label + (checked ? "已开启" : "已关闭"));
    }

    @Override public boolean performClick() {
        super.performClick();
        setCheckedAnimated(!checked);
        if (listener != null) listener.onCheckedChanged(checked);
        return true;
    }

    private void setCheckedAnimated(boolean value) {
        checked = value;
        updateContentDescription();
        final float from = anim;
        final float to = value ? 1f : 0f;
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(180);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                anim = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) { animator.cancel(); animator = null; }
        super.onDetachedFromWindow();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(resolveSize(Ui.dp(getContext(), 52), widthMeasureSpec),
                resolveSize(Ui.dp(getContext(), 32), heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float trackH = Ui.dp(getContext(), 30);
        float top = (h - trackH) / 2f;
        track.set(Ui.dp(getContext(), 1), top, w - Ui.dp(getContext(), 1), top + trackH);
        paint.setColor(blend(0xFFE9E9EA, Ui.GREEN, anim));
        canvas.drawRoundRect(track, trackH / 2f, trackH / 2f, paint);

        float radius = Ui.dp(getContext(), 13f);
        float leftX = Ui.dp(getContext(), 2) + radius;
        float rightX = w - Ui.dp(getContext(), 2) - radius;
        float cx = leftX + (rightX - leftX) * anim;
        canvas.drawCircle(cx, h / 2f, radius, knobPaint);
    }

    private static int blend(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = (int) (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * k);
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * k);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * k);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * k);
        return Color.argb(a, r, g, b);
    }
}