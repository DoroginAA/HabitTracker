package ru.okei.habittracker.ui.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import ru.okei.habittracker.R;

/** Столбчатая диаграмма активности за последние семь дней. */
public class WeeklyChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] counts = new int[]{0, 0, 0, 0, 0, 0, 0};
    private String[] labels = new String[]{"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
    private int todayIndex = 6;
    private int primary, secondary, variant, trackColor, softText;
    private Typeface regular, bold;

    public WeeklyChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        primary = ContextCompat.getColor(context, R.color.primary);
        secondary = ContextCompat.getColor(context, R.color.secondary);
        variant = ContextCompat.getColor(context, R.color.onSurface);
        trackColor = ContextCompat.getColor(context, R.color.surfaceVariant);
        softText = ContextCompat.getColor(context, R.color.onSurfaceVariant);
        regular = ResourcesCompat.getFont(context, R.font.manrope);
        bold = regular == null ? null : Typeface.create(regular, Typeface.BOLD);
    }

    public void setData(int[] newCounts, String[] newLabels, int highlightIndex) {
        if (newCounts != null && newCounts.length == 7) counts = newCounts;
        if (newLabels != null && newLabels.length == 7) labels = newLabels;
        todayIndex = highlightIndex;
        invalidate();
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float top = dp(24), bottom = h - dp(30);
        float chartHeight = bottom - top;
        int max = 1;
        int total = 0;
        for (int c : counts) { max = Math.max(max, c); total += c; }
        float slot = w / 7f;
        float barWidth = Math.min(dp(28), slot * 0.48f);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(trackColor);
        for (int i = 0; i < 7; i++) {
            float left = slot * i + (slot - barWidth) / 2f;
            RectF r = new RectF(left, top, left + barWidth, bottom);
            canvas.drawRoundRect(r, barWidth / 2f, barWidth / 2f, paint);
        }
        for (int i = 0; i < 7; i++) {
            int value = counts[i];
            float ratio = value / (float) max;
            float barHeight = value == 0 ? 0 : Math.max(dp(12), ratio * chartHeight);
            float left = slot * i + (slot - barWidth) / 2f;
            if (value > 0) {
                paint.setColor(i == todayIndex ? secondary : primary);
                if (i != todayIndex) paint.setAlpha(125); else paint.setAlpha(255);
                RectF r = new RectF(left, bottom - barHeight, left + barWidth, bottom);
                canvas.drawRoundRect(r, barWidth / 2f, barWidth / 2f, paint);
                paint.setAlpha(255);
                paint.setTextSize(dp(12));
                paint.setTypeface(bold);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(i == todayIndex ? primary : variant);
                canvas.drawText(String.valueOf(value), slot * i + slot / 2f, bottom - barHeight - dp(7), paint);
            }
            paint.setTextSize(dp(12));
            paint.setTypeface(i == todayIndex ? bold : regular);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(i == todayIndex ? primary : softText);
            canvas.drawText(labels[i], slot * i + slot / 2f, h - dp(7), paint);
        }
    }
}
