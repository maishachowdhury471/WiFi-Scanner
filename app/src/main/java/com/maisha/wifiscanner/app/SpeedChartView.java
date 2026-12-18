package com.maisha.wifiscanner.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Simple bar chart of the last speed-test download results.
 * No external chart library — plain Canvas drawing.
 * Colors come from resources, so light and dark mode both work.
 */
public class SpeedChartView extends View {

    private List<Float> values = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int barColor;
    private int bestColor;
    private float density = 1f;

    public SpeedChartView(Context context) {
        super(context);
        init();
    }

    public SpeedChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        Context ctx = getContext();
        density = ctx.getResources().getDisplayMetrics().density;
        float sp = ctx.getResources().getDisplayMetrics().scaledDensity;
        barColor = ContextCompat.getColor(ctx, R.color.signal_strong);
        bestColor = ContextCompat.getColor(ctx, R.color.tan);
        textPaint.setColor(ContextCompat.getColor(ctx, R.color.secondary));
        textPaint.setTextSize(11f * sp);
        textPaint.setTextAlign(Paint.Align.CENTER);
        emptyPaint.setColor(ContextCompat.getColor(ctx, R.color.sage));
        emptyPaint.setTextSize(13f * sp);
        emptyPaint.setTextAlign(Paint.Align.CENTER);
        basePaint.setColor(ContextCompat.getColor(ctx, R.color.divider));
        basePaint.setStrokeWidth(1.2f * density);
    }

    public void setData(List<Float> v) {
        values = v == null ? new ArrayList<>() : new ArrayList<>(v);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (values.isEmpty()) {
            canvas.drawText(getContext().getString(R.string.chart_empty),
                    w / 2f, h / 2f, emptyPaint);
            return;
        }
        float max = 10f;
        for (float v : values) if (v > max) max = v;
        int n = values.size();
        float slot = (float) w / n;
        float barW = Math.min(slot * 0.6f, 33f * density);
        float base = h - 5f * density;
        float inset = 3f * density;
        canvas.drawLine(inset, base, w - inset, base, basePaint);
        float topPad = 17f * density;
        for (int i = 0; i < n; i++) {
            float v = values.get(i);
            float bh = Math.max(3f * density,
                    (v / max) * (h - topPad - 8f * density));
            float cx = slot * i + slot / 2f;
            float top = base - bh;
            barPaint.setColor(v >= max ? bestColor : barColor);
            float radius = Math.min(barW / 2f, 7f * density);
            canvas.drawRoundRect(cx - barW / 2f, top, cx + barW / 2f, base + radius,
                    radius, radius, barPaint);
            String label = String.format(Locale.US, "%.0f", v);
            canvas.drawText(label, cx, Math.max(top - 3f * density, 13f * density), textPaint);
        }
    }
}
