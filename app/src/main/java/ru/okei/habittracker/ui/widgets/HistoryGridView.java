package ru.okei.habittracker.ui.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import ru.okei.habittracker.R;

/** Сетка из 30 дней: цветные ячейки отмечают выполнение, нажатие переключает день. */
public class HistoryGridView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LocalDate startDate = LocalDate.now().minusDays(29);
    private LocalDate endDate = LocalDate.now();
    private LocalDate habitStart = LocalDate.now().minusDays(29);
    private LocalDate habitEnd = null;
    private final Set<LocalDate> completed = new HashSet<>();
    private Consumer<LocalDate> onDayClick;
    private Typeface regular, bold;
    private int primary, onPrimary, secondary, onSecondary, surface, outline, softText, onSurface;
    private final DateTimeFormatter accessibilityFormat = DateTimeFormatter.ofPattern("d MMMM", new Locale("ru"));
    private static final String[] WEEKDAYS = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};

    public HistoryGridView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        primary = ContextCompat.getColor(context, R.color.primary);
        onPrimary = ContextCompat.getColor(context, R.color.onPrimary);
        secondary = ContextCompat.getColor(context, R.color.secondary);
        onSecondary = ContextCompat.getColor(context, R.color.onSecondary);
        surface = ContextCompat.getColor(context, R.color.surface);
        outline = ContextCompat.getColor(context, R.color.outlineVariant);
        softText = ContextCompat.getColor(context, R.color.onSurfaceVariant);
        onSurface = ContextCompat.getColor(context, R.color.onSurface);
        regular = ResourcesCompat.getFont(context, R.font.manrope);
        bold = regular == null ? null : Typeface.create(regular, Typeface.BOLD);
        setClickable(true);
    }

    public void setData(LocalDate habitStart, LocalDate habitEnd, Set<LocalDate> done, Consumer<LocalDate> listener) {
        this.endDate = LocalDate.now();
        this.startDate = endDate.minusDays(29);
        this.habitStart = habitStart;
        this.habitEnd = habitEnd;
        completed.clear();
        completed.addAll(done);
        onDayClick = listener;
        invalidate();
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private float cellWidth() { return getWidth() / 7f; }
    private float gridTop() { return dp(28); }
    private float cellHeight() { return (getHeight() - gridTop()) / 5f; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cw = cellWidth();
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(11));
        paint.setTypeface(regular);
        paint.setColor(softText);
        for (int i = 0; i < 7; i++) {
            canvas.drawText(WEEKDAYS[i], cw * i + cw / 2f, dp(13), paint);
        }
        float top = gridTop();
        float ch = cellHeight();
        float radius = dp(15);
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 30; i++) {
            LocalDate date = startDate.plusDays(i);
            int col = i % 7, row = i / 7;
            float cx = cw * col + cw / 2f;
            float cy = top + ch * row + ch / 2f;
            boolean inRange = !date.isBefore(habitStart) && !date.isAfter(today)
                    && (habitEnd == null || !date.isAfter(habitEnd));
            boolean done = completed.contains(date);
            if (done && inRange) {
                paint.setColor(date.equals(today) ? secondary : primary);
                canvas.drawRoundRect(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), radius, radius, paint);
                paint.setColor(date.equals(today) ? onSecondary : onPrimary);
            } else {
                paint.setColor(inRange ? surface : ColorUtilsAlpha.alpha(softText, 35));
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), radius, radius, paint);
                if (!inRange) {
                    paint.setColor(ColorUtilsAlpha.alpha(softText, 90));
                } else {
                    paint.setColor(outline);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(1));
                    canvas.drawRoundRect(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), radius, radius, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(date.equals(today) ? primary : onSurface);
                }
            }
            paint.setTypeface(date.equals(today) || done ? bold : regular);
            paint.setTextSize(dp(13));
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText(String.valueOf(date.getDayOfMonth()), cx, cy - (fm.ascent + fm.descent) / 2f, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && onDayClick != null) {
            float cw = cellWidth(), ch = cellHeight();
            int col = (int) (event.getX() / cw);
            int row = (int) ((event.getY() - gridTop()) / ch);
            if (col >= 0 && col < 7 && row >= 0 && row < 5) {
                int index = row * 7 + col;
                if (index >= 0 && index < 30) {
                    LocalDate date = startDate.plusDays(index);
                    LocalDate today = LocalDate.now();
                    boolean inRange = !date.isBefore(habitStart) && !date.isAfter(today)
                            && (habitEnd == null || !date.isAfter(habitEnd));
                    if (inRange) {
                        performClick();
                        onDayClick.accept(date);
                        return true;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    /** Небольшой помощник для полупрозрачных цветов без зависимости от ColorUtils. */
    private static final class ColorUtilsAlpha {
        static int alpha(int color, int alpha) { return (color & 0x00FFFFFF) | ((alpha & 0xff) << 24); }
    }
}
