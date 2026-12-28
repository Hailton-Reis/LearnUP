package br.com.learnup;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

final class StudyMeter extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fill;
    private final int track;
    private final float target;
    private final boolean motion;
    private float progress;
    private ValueAnimator animator;

    StudyMeter(Context context, int count, int total, int fill, int track, boolean motion) {
        super(context);
        this.fill = fill;
        this.track = track;
        this.motion = motion;
        target = total == 0 ? 0 : Math.max(0f, Math.min(1f, (float) count / total));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        progress = target;
        if (!motion || target == 0 || !ValueAnimator.areAnimatorsEnabled()) return;
        animator = ValueAnimator.ofFloat(0f, target);
        animator.setDuration(320);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(value -> {
            progress = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        float radius = getHeight() / 2f;
        paint.setColor(track);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, paint);
        if (progress > 0) {
            paint.setColor(fill);
            canvas.drawRoundRect(0, 0, getWidth() * progress, getHeight(), radius, radius, paint);
        }
    }
}
