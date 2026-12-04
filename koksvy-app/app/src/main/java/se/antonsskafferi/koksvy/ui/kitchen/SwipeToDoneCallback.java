package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import se.antonsskafferi.koksvy.R;

/**
 * Svep åt vänster = rättgången klar. Bara vänster (svep uppåt skulle krocka med scrollningen).
 * Gräns 30 % av lappens bredd: förbi -> lappen glider ut och tonar bort, under -> studsar tillbaka.
 */
public class SwipeToDoneCallback extends ItemTouchHelper.SimpleCallback {

    public interface Listener {
        /** true bara på fliken "Alla". */
        boolean isSwipeEnabled();

        /** "✓ Förrätt klar" för lappen på given position. */
        String labelFor(int position);

        /** Lappen har svepts förbi gränsen. */
        void onSwipedDone(int position);
    }

    private static final float THRESHOLD = 0.30f;
    private static final float MIN_BG_ALPHA = 0.25f;
    private static final float TEXT_SCALE_PAST_THRESHOLD = 1.15f;

    private final Listener listener;
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final float textMargin;

    public SwipeToDoneCallback(Context context, Listener listener) {
        super(0, ItemTouchHelper.LEFT);
        this.listener = listener;

        backgroundPaint.setColor(ContextCompat.getColor(context, R.color.swipe_done));
        textPaint.setColor(ContextCompat.getColor(context, R.color.white));
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 26,
                context.getResources().getDisplayMetrics()));
        textPaint.setTypeface(ResourcesCompat.getFont(context, R.font.dm_sans_extrabold));

        radius = context.getResources().getDimension(R.dimen.ticket_corner);
        textMargin = context.getResources().getDimension(R.dimen.swipe_text_margin);
    }

    @Override
    public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                          @NonNull RecyclerView.ViewHolder target) {
        return false;
    }

    @Override
    public int getSwipeDirs(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
        return listener.isSwipeEnabled() ? ItemTouchHelper.LEFT : 0;
    }

    @Override
    public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
        return THRESHOLD;
    }

    /** Ett snabbt "flick" ska inte räcka – gränsen på 30 % gäller alltid. */
    @Override
    public float getSwipeEscapeVelocity(float defaultValue) {
        return Float.MAX_VALUE;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
        int position = vh.getBindingAdapterPosition();
        if (position != RecyclerView.NO_POSITION) {
            listener.onSwipedDone(position);
        }
    }

    @Override
    public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                            float dX, float dY, int actionState, boolean isCurrentlyActive) {
        View item = vh.itemView;

        if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
            float width = item.getWidth();
            float distance = Math.abs(dX);
            float limit = width * THRESHOLD;
            boolean pastThreshold = distance >= limit;

            // Grön bakgrund: alfa ökar med dragsträckan, minst 0,25
            float alpha = Math.max(MIN_BG_ALPHA, Math.min(1f, distance / limit));
            backgroundPaint.setAlpha(Math.round(alpha * 255));
            float left = Math.max(item.getLeft(), item.getRight() + dX - 2 * radius);
            rect.set(left, item.getTop(), item.getRight(), item.getBottom());
            c.drawRoundRect(rect, radius, radius, backgroundPaint);

            // "✓ Förrätt klar" till höger, skalas till 1,15 förbi gränsen
            String label = listener.labelFor(vh.getBindingAdapterPosition());
            textPaint.setAlpha(Math.round(Math.max(alpha, 0.6f) * 255));
            float x = item.getRight() - textMargin;
            float y = item.getTop() + item.getHeight() / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
            float scale = pastThreshold ? TEXT_SCALE_PAST_THRESHOLD : 1f;
            c.save();
            c.scale(scale, scale, x, item.getTop() + item.getHeight() / 2f);
            c.drawText(label, x, y, textPaint);
            c.restore();

            // Släppt förbi gränsen: lappen glider ut och tonar bort
            if (!isCurrentlyActive && pastThreshold) {
                float fade = (distance - limit) / Math.max(1f, width - limit);
                item.setAlpha(Math.max(0f, 1f - fade));
            } else {
                item.setAlpha(1f);
            }
        }

        super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive);
    }

    @Override
    public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
        vh.itemView.setAlpha(1f);
        super.clearView(rv, vh);
    }
}
