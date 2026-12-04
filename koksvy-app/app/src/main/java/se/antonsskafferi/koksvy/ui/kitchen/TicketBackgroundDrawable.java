package se.antonsskafferi.koksvy.ui.kitchen;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import se.antonsskafferi.koksvy.R;

/**
 * Lappens bakgrund: #FFFDFA, 1dp kant #E5DDD4, hörnradie 16dp och 8dp vänsterkant i
 * rättgångens färg. Kan även visa en kort orange glöd när lappen är ny.
 */
public class TicketBackgroundDrawable extends Drawable {

    private static final float GLOW_START_ALPHA = 0.45f;
    private static final long GLOW_HOLD_MS = 250;
    private static final long GLOW_FADE_MS = 1200;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final float radius;
    private final float edgeWidth;
    private final float strokeWidth;
    private final float glowWidth;
    @ColorInt private final int glowColor;

    private final RectF rect = new RectF();
    private final Path clipPath = new Path();

    private float glowAlpha = 0f;
    @Nullable private ValueAnimator glowAnimator;

    public TicketBackgroundDrawable(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        radius = context.getResources().getDimension(R.dimen.ticket_corner);
        edgeWidth = context.getResources().getDimension(R.dimen.ticket_edge);
        glowWidth = context.getResources().getDimension(R.dimen.ticket_glow);
        strokeWidth = density;
        glowColor = ContextCompat.getColor(context, R.color.brand);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(ContextCompat.getColor(context, R.color.ticket_bg));
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(strokeWidth);
        strokePaint.setColor(ContextCompat.getColor(context, R.color.ticket_stroke));
        edgePaint.setStyle(Paint.Style.FILL);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(glowWidth);
    }

    public void setCourseColor(@ColorInt int color) {
        edgePaint.setColor(color);
        invalidateSelf();
    }

    /** Kort orange glöd: syns direkt med ca 45 % alfa och tonar bort på 1,2 s. */
    public void startGlow() {
        cancelGlow();
        glowAlpha = GLOW_START_ALPHA;
        glowAnimator = ValueAnimator.ofFloat(GLOW_START_ALPHA, 0f);
        glowAnimator.setStartDelay(GLOW_HOLD_MS);
        glowAnimator.setDuration(GLOW_FADE_MS);
        glowAnimator.setInterpolator(new DecelerateInterpolator());
        glowAnimator.addUpdateListener(a -> {
            glowAlpha = (float) a.getAnimatedValue();
            invalidateSelf();
        });
        glowAnimator.start();
        invalidateSelf();
    }

    public void cancelGlow() {
        if (glowAnimator != null) {
            glowAnimator.cancel();
            glowAnimator = null;
        }
        if (glowAlpha != 0f) {
            glowAlpha = 0f;
            invalidateSelf();
        }
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        super.onBoundsChange(bounds);
        rect.set(bounds);
        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (rect.isEmpty()) return;
        canvas.save();
        canvas.clipPath(clipPath);

        // Bakgrund
        canvas.drawRoundRect(rect, radius, radius, fillPaint);
        // 1dp kant runt hela lappen
        float half = strokeWidth / 2f;
        canvas.drawRoundRect(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half,
                radius - half, radius - half, strokePaint);
        // 8dp vänsterkant i rättgångens färg (klipps av de rundade hörnen)
        canvas.drawRect(rect.left, rect.top, rect.left + edgeWidth, rect.bottom, edgePaint);

        // Glöd för ny lapp
        if (glowAlpha > 0f) {
            glowPaint.setColor(glowColor);
            glowPaint.setAlpha(Math.round(glowAlpha * 255));
            float g = glowWidth / 2f;
            canvas.drawRoundRect(rect.left + g, rect.top + g, rect.right - g, rect.bottom - g,
                    radius - g, radius - g, glowPaint);
        }
        canvas.restore();
    }

    @Override
    public void getOutline(@NonNull Outline outline) {
        // Ger rätt form på skuggan (elevation).
        outline.setRoundRect(getBounds(), radius);
    }

    @Override
    public void setAlpha(int alpha) {
        // Används inte – lappen tonas med View.setAlpha.
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        // Används inte.
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
