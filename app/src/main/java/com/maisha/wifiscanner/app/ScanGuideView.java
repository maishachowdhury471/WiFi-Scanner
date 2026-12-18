package com.maisha.wifiscanner.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

/**
 * Centered QR scan guide: four rounded corner brackets drawn exactly in
 * the middle of the camera preview, sized from the smaller preview
 * dimension so it stays aligned on every portrait phone size.
 */
public class ScanGuideView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public ScanGuideView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        init();
    }

    public ScanGuideView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(ContextCompat.getColor(getContext(), R.color.cream_text));
        // Soft shadow so the guide reads on bright camera scenes too.
        paint.setShadowLayer(4f * density, 0, 1.5f * density, 0x66000000);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float size = Math.min(w, h) * 0.72f;
        float left = (w - size) / 2f;
        float top = (h - size) / 2f;
        float right = left + size;
        float bottom = top + size;
        float corner = 26f * density;   // bracket arm length
        float radius = 18f * density;   // bracket corner radius

        RectF tl = new RectF(left, top, left + 2 * radius, top + 2 * radius);
        RectF tr = new RectF(right - 2 * radius, top, right, top + 2 * radius);
        RectF bl = new RectF(left, bottom - 2 * radius, left + 2 * radius, bottom);
        RectF br = new RectF(right - 2 * radius, bottom - 2 * radius, right, bottom);

        // Top-left
        canvas.drawLine(left + corner, top, left + radius, top, paint);
        canvas.drawArc(tl, 180, 90, false, paint);
        canvas.drawLine(left, top + radius, left, top + corner, paint);
        // Top-right
        canvas.drawLine(right - corner, top, right - radius, top, paint);
        canvas.drawArc(tr, 270, 90, false, paint);
        canvas.drawLine(right, top + radius, right, top + corner, paint);
        // Bottom-left
        canvas.drawLine(left, bottom - corner, left, bottom - radius, paint);
        canvas.drawArc(bl, 90, 90, false, paint);
        canvas.drawLine(left + radius, bottom, left + corner, bottom, paint);
        // Bottom-right
        canvas.drawLine(right, bottom - corner, right, bottom - radius, paint);
        canvas.drawArc(br, 0, 90, false, paint);
        canvas.drawLine(right - radius, bottom, right - corner, bottom, paint);
    }
}
