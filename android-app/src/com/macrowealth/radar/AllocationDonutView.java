package com.macrowealth.radar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 原生轻量环形资产配置图表（零第三方依赖，适配高刷新率屏幕）。
 */
public class AllocationDonutView extends View {

    public static class Slice {
        public final String label;
        public final float weightPct;
        public final int color;

        public Slice(String label, float weightPct, int color) {
            this.label = label;
            this.weightPct = weightPct;
            this.color = color;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerSubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private String centerTitle = "¥100万";
    private String centerSub = "防守保本";

    public AllocationDonutView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(22f * d);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);

        bgPaint.setStyle(Paint.Style.STROKE);
        bgPaint.setStrokeWidth(22f * d);
        bgPaint.setColor(Color.parseColor("#1E293B"));

        centerTitlePaint.setColor(Color.parseColor("#F8FAFC"));
        centerTitlePaint.setTextAlign(Paint.Align.CENTER);
        centerTitlePaint.setTextSize(17f * d);
        centerTitlePaint.setFakeBoldText(true);

        centerSubPaint.setColor(Color.parseColor("#94A3B8"));
        centerSubPaint.setTextAlign(Paint.Align.CENTER);
        centerSubPaint.setTextSize(11f * d);
    }

    public void setData(List<Slice> data, String title, String sub) {
        slices.clear();
        if (data != null) {
            slices.addAll(data);
        }
        if (title != null) centerTitle = title;
        if (sub != null) centerSub = sub;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float pad = arcPaint.getStrokeWidth() / 2f + 10f;
        float size = Math.min(w, h) - pad * 2f;
        float left = (w - size) / 2f;
        float top = (h - size) / 2f;
        oval.set(left, top, left + size, top + size);

        canvas.drawOval(oval, bgPaint);

        float total = 0f;
        for (Slice s : slices) {
            total += Math.max(0f, s.weightPct);
        }
        if (total > 0f) {
            float startAngle = -90f;
            for (Slice s : slices) {
                float sweep = (s.weightPct / total) * 360f;
                if (sweep <= 0.2f) continue;
                arcPaint.setColor(s.color);
                canvas.drawArc(oval, startAngle, Math.max(0.5f, sweep - 1.5f), false, arcPaint);
                startAngle += sweep;
            }
        }

        float cx = w / 2f;
        float cy = h / 2f;
        canvas.drawText(centerTitle, cx, cy - 3f, centerTitlePaint);
        canvas.drawText(centerSub, cx, cy + centerSubPaint.getTextSize() + 6f, centerSubPaint);
    }
}
