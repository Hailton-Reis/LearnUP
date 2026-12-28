package br.com.learnup;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Small interface pictograms. The LearnUp brand itself is a packaged PNG. */
final class InterfaceGraphic extends Drawable {
    enum Shape { HOME, BOOK, CHART, SETTINGS, TABLE, CODE, LINK, CHECK, NEXT }

    private final Shape shape;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    InterfaceGraphic(Shape shape, int color) {
        this.shape = shape;
        paint.setColor(color);
        paint.setStrokeWidth(1.7f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        var bounds = getBounds();
        int restore = canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
        switch (shape) {
            case HOME -> {
                path(canvas, 3.5f, 10, 12, 3.5f, 20.5f, 10, 20.5f, 20, 3.5f, 20, 3.5f, 10);
                path(canvas, 10, 20, 10, 14, 14, 14, 14, 20);
            }
            case BOOK -> {
                path(canvas, 12, 19, 9, 17.5f, 3, 17.5f, 3, 5, 9, 5, 12, 7,
                    15, 5, 21, 5, 21, 17.5f, 15, 17.5f, 12, 19, 12, 7);
            }
            case CHART -> {
                path(canvas, 4, 5, 4, 20, 21, 20);
                path(canvas, 8, 15, 12, 11, 15, 13, 20, 7);
                path(canvas, 17, 7, 20, 7, 20, 10);
            }
            case SETTINGS -> {
                path(canvas, 4, 6, 20, 6);
                path(canvas, 4, 12, 20, 12);
                path(canvas, 4, 18, 20, 18);
                path(canvas, 8, 4, 8, 8);
                path(canvas, 15, 10, 15, 14);
                path(canvas, 10, 16, 10, 20);
            }
            case TABLE -> {
                canvas.drawRoundRect(3.5f, 5, 20.5f, 19, 2, 2, paint);
                path(canvas, 3.5f, 10, 20.5f, 10);
                path(canvas, 3.5f, 14.5f, 20.5f, 14.5f);
                path(canvas, 10, 10, 10, 19);
            }
            case CODE -> {
                path(canvas, 8, 7.5f, 3.5f, 12, 8, 16.5f);
                path(canvas, 16, 7.5f, 20.5f, 12, 16, 16.5f);
                path(canvas, 13.5f, 5, 10.5f, 19);
            }
            case LINK -> {
                path(canvas, 7, 7, 11, 3.5f, 15, 3.5f, 17.5f, 6, 17.5f, 9, 14, 12);
                path(canvas, 10, 12, 6.5f, 15, 6.5f, 18, 9, 20.5f, 13, 20.5f, 17, 17);
            }
            case CHECK -> path(canvas, 5, 12, 10, 17, 19, 7);
            case NEXT -> path(canvas, 9, 6, 15, 12, 9, 18);
        }
        canvas.restoreToCount(restore);
    }

    private void path(Canvas canvas, float... points) {
        Path line = new Path();
        line.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) line.lineTo(points[i], points[i + 1]);
        canvas.drawPath(line, paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
