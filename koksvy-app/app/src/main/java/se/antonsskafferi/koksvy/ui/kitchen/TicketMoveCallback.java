package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import se.antonsskafferi.koksvy.R;

/**
 * Samma ItemTouchHelper sköter både flytt och svep på fliken "Alla":
 * <ul>
 *   <li>Håll in ett kort och dra uppåt/nedåt = ändra ordningen. Kortet lyfts och det vibrerar
 *       kort. Under dragningen flyttas kortet bara i adapterns lokala lista; när kocken släpper
 *       anropas {@link KitchenViewModel#moveTicket(String, int)} en gång.</li>
 *   <li>Svep åt vänster = rättgången klar. Gräns 30 % av lappens bredd: förbi -> lappen glider
 *       ut och tonar bort, under -> studsar tillbaka.</li>
 *   <li>Ett vanligt drag uppåt/nedåt utan långtryck scrollar listan som vanligt.</li>
 * </ul>
 * I "Klara" går det varken att flytta eller svepa.
 *
 * Medan kocken drar är {@link #isDragging()} true; då ska skärmen vänta med submitList tills
 * kortet har släppts (se {@link Listener#onDragEnded()}).
 */
public class TicketMoveCallback extends ItemTouchHelper.Callback {

    public interface Listener {
        /** true bara på fliken "Alla". */
        boolean isAllTab();

        /** Lappen har svepts förbi gränsen. */
        void onSwipedDone(int position);

        /** Kortet har släppts och ViewModel har fått den nya platsen: visa senaste listan. */
        void onDragEnded();
    }

    private static final float THRESHOLD = 0.30f;
    private static final float MIN_BG_ALPHA = 0.25f;
    private static final float TEXT_SCALE_PAST_THRESHOLD = 1.15f;
    /** Kortet skalas upp lite medan det dras. */
    private static final float DRAG_SCALE = 1.02f;
    /** Hur högt kortet lyfts medan det dras. */
    private static final float DRAG_LIFT_DP = 8f;

    private final TicketAdapter adapter;
    private final KitchenViewModel viewModel;
    private final Listener listener;
    private final Context context;
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final float textMargin;
    private final float dragLift;

    private boolean isDragging;
    /** Kortet som dras, dess id och var det började. */
    @Nullable private RecyclerView.ViewHolder dragged;
    @Nullable private String draggedId;
    private int dragFrom = RecyclerView.NO_POSITION;

    public TicketMoveCallback(Context context, TicketAdapter adapter, KitchenViewModel viewModel,
                              Listener listener) {
        this.context = context;
        this.adapter = adapter;
        this.viewModel = viewModel;
        this.listener = listener;

        backgroundPaint.setColor(ContextCompat.getColor(context, R.color.swipe_done));
        textPaint.setColor(ContextCompat.getColor(context, R.color.white));
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 26,
                context.getResources().getDisplayMetrics()));
        textPaint.setTypeface(ResourcesCompat.getFont(context, R.font.dm_sans_extrabold));

        radius = context.getResources().getDimension(R.dimen.ticket_corner);
        textMargin = context.getResources().getDimension(R.dimen.swipe_text_margin);
        dragLift = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, DRAG_LIFT_DP,
                context.getResources().getDisplayMetrics());
    }

    /** true medan kocken drar ett kort – då får listan inte uppdateras. */
    public boolean isDragging() {
        return isDragging;
    }

    @Override
    public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
        if (!listener.isAllTab()) return 0;
        return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, ItemTouchHelper.LEFT);
    }

    @Override
    public boolean isLongPressDragEnabled() {
        return true;
    }

    @Override
    public boolean isItemViewSwipeEnabled() {
        return true;
    }

    // ---------------------------------------------------------------- Flytt

    /** Byter bara plats i adapterns lokala lista; ViewModel anropas först när kortet släpps. */
    @Override
    public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                          @NonNull RecyclerView.ViewHolder target) {
        int from = vh.getBindingAdapterPosition();
        int to = target.getBindingAdapterPosition();
        if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false;
        adapter.moveItem(from, to);
        return true;
    }

    @Override
    public void onSelectedChanged(@Nullable RecyclerView.ViewHolder vh, int actionState) {
        super.onSelectedChanged(vh, actionState);
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
            int position = vh.getBindingAdapterPosition();
            if (position == RecyclerView.NO_POSITION) return;
            isDragging = true;
            dragged = vh;
            dragFrom = position;
            draggedId = adapter.itemAt(position).ticket.getId();

            // Lyft kortet och vibrera kort.
            View item = vh.itemView;
            item.setTranslationZ(dragLift);
            item.setScaleX(DRAG_SCALE);
            item.setScaleY(DRAG_SCALE);
            item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    }

    // ---------------------------------------------------------------- Svep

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
            String label = adapter.swipeLabel(context, vh.getBindingAdapterPosition());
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

    // ---------------------------------------------------------------- Släpp

    @Override
    public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
        View item = vh.itemView;
        item.setAlpha(1f);
        item.setTranslationZ(0f);
        item.setScaleX(1f);
        item.setScaleY(1f);
        super.clearView(rv, vh);

        if (isDragging && vh == dragged) {
            int to = vh.getBindingAdapterPosition();
            String id = draggedId;
            boolean moved = to != RecyclerView.NO_POSITION && to != dragFrom && id != null;

            isDragging = false;
            dragged = null;
            draggedId = null;
            dragFrom = RecyclerView.NO_POSITION;

            if (moved && viewModel.moveTicket(id, to)) {
                adapter.glow(vh);
            }
            // Visa det som kommit in under dragningen (eller lägg tillbaka om flytten nekades).
            listener.onDragEnded();
        }
    }
}
