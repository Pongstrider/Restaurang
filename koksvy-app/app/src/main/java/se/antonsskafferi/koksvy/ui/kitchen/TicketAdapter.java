package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.flexbox.FlexboxLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.data.RepositoryProvider;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;
import se.antonsskafferi.koksvy.util.TimeFormat;

/**
 * Visar lapparna. Ren vy – all logik ligger i KitchenViewModel.
 *
 * Adaptern håller listan i en egen ArrayList (i stället för ListAdapter) så att kocken kan
 * flytta kort lokalt med {@link #moveItem(int, int)} medan kortet dras. Nya listor diffas
 * synkront mot den lokala ordningen, så att listan från ViewModel efter flytten (samma ordning)
 * inte ger några extra flyttar.
 */
public class TicketAdapter extends RecyclerView.Adapter<TicketAdapter.TicketViewHolder> {

    /** Lappar vars firedAt är yngre än så här får en kort glöd när de dyker upp. */
    private static final long NEW_TICKET_MS = 45_000;

    /** Den ordning som visas just nu, även under en flytt. */
    private final List<TicketItem> items = new ArrayList<>();

    /** Lappar som redan har glött, så att glöden bara visas en gång. */
    private final Set<String> glowShown = new HashSet<>();
    /** Alla LAGA-lappar adaptern har sett, för att känna igen kort som dyker upp senare. */
    private final Set<String> seen = new HashSet<>();
    /** Kort som dykt upp efter första listan (t.ex. släppta från "Väntar") och ska glöda. */
    private final Set<String> pendingGlow = new HashSet<>();
    private boolean firstListShown;

    public TicketAdapter() {
        setHasStableIds(true);
    }

    /** Ny lista från ViewModel. null tömmer listan. */
    public void submitList(@Nullable List<TicketItem> newList) {
        submitList(newList, null);
    }

    /** Som {@link #submitList(List)}, och kör commitCallback när listan har uppdaterats. */
    public void submitList(@Nullable List<TicketItem> newList, @Nullable Runnable commitCallback) {
        List<TicketItem> next = newList == null ? new ArrayList<>() : new ArrayList<>(newList);
        if (items.isEmpty() || next.isEmpty()) {
            int oldSize = items.size();
            items.clear();
            if (oldSize > 0) notifyItemRangeRemoved(0, oldSize);
            items.addAll(next);
            if (!next.isEmpty()) notifyItemRangeInserted(0, next.size());
        } else {
            final List<TicketItem> old = new ArrayList<>(items);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return old.size();
                }

                @Override
                public int getNewListSize() {
                    return next.size();
                }

                @Override
                public boolean areItemsTheSame(int o, int n) {
                    return old.get(o).ticket.getId().equals(next.get(n).ticket.getId());
                }

                @Override
                public boolean areContentsTheSame(int o, int n) {
                    return old.get(o).equals(next.get(n));
                }
            });
            items.clear();
            items.addAll(next);
            diff.dispatchUpdatesTo(this);
        }
        onCurrentListChanged(items);
        if (commitCallback != null) commitCallback.run();
    }

    /**
     * Flyttar ett kort i den lokala listan medan kocken drar det. ViewModel får veta den nya
     * platsen först när kortet släpps.
     */
    public void moveItem(int from, int to) {
        if (from == to || from < 0 || to < 0 || from >= items.size() || to >= items.size()) return;
        items.add(to, items.remove(from));
        notifyItemMoved(from, to);
    }

    /** Kort glöd på ett kort som just flyttats, som för ett nytt kort. */
    public void glow(@NonNull RecyclerView.ViewHolder holder) {
        if (holder instanceof TicketViewHolder) {
            ((TicketViewHolder) holder).background.startGlow();
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /**
     * Kort som inte fanns förut ska glöda när de dyker upp – även en rättgång som släpps från
     * "Väntar" efter ett sent tick, då firedAt (= releaseAt) kan vara äldre än {@link #NEW_TICKET_MS}.
     */
    private void onCurrentListChanged(@NonNull List<TicketItem> currentList) {
        boolean any = false;
        for (TicketItem item : currentList) {
            if (item.ticket.getState() != TicketState.LAGA) continue;
            any = true;
            if (seen.add(item.ticket.getId()) && firstListShown) {
                pendingGlow.add(item.ticket.getId());
            }
        }
        if (any) firstListShown = true;
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).ticket.getId().hashCode();
    }

    @NonNull
    @Override
    public TicketViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ticket, parent, false);
        return new TicketViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TicketViewHolder holder, int position) {
        TicketItem item = items.get(position);
        holder.bind(item);

        Ticket t = item.ticket;
        boolean recent = t.getFiredAt() != null
                && RepositoryProvider.clock().now() - t.getFiredAt() < NEW_TICKET_MS;
        boolean isNew = t.getState() == TicketState.LAGA && (recent || pendingGlow.remove(t.getId()));
        if (isNew && glowShown.add(t.getId())) {
            holder.background.startGlow();
        }
    }

    @Override
    public void onViewRecycled(@NonNull TicketViewHolder holder) {
        holder.background.cancelGlow();
        super.onViewRecycled(holder);
    }

    /** Texten bakom lappen vid svep, t.ex. "✓ Förrätt klar". */
    public String swipeLabel(Context context, int position) {
        if (position < 0 || position >= getItemCount()) return "";
        return context.getString(R.string.swipe_done, items.get(position).ticket.getCourse().getLabel());
    }

    public TicketItem itemAt(int position) {
        return items.get(position);
    }

    // ---------------------------------------------------------------- ViewHolder

    static class TicketViewHolder extends RecyclerView.ViewHolder {
        final TicketBackgroundDrawable background;
        private final Context context;
        private final TextView table;
        private final TextView course;
        private final LinearLayout steps;
        private final View servedBox;
        private final TextView served;
        private final TextView orderNumber;
        private final FlexboxLayout dishes;
        private final DishViewBinder dishBinder;

        TicketViewHolder(@NonNull View itemView) {
            super(itemView);
            context = itemView.getContext();
            View card = itemView.findViewById(R.id.ticket_card);
            background = new TicketBackgroundDrawable(context);
            card.setBackground(background);

            table = itemView.findViewById(R.id.text_table);
            course = itemView.findViewById(R.id.text_course);
            steps = itemView.findViewById(R.id.steps_container);
            servedBox = itemView.findViewById(R.id.served_box);
            served = itemView.findViewById(R.id.text_served);
            orderNumber = itemView.findViewById(R.id.text_order_number);
            dishes = itemView.findViewById(R.id.dishes_container);
            dishBinder = new DishViewBinder(context);
        }

        void bind(TicketItem item) {
            Ticket t = item.ticket;
            int courseColor = ContextCompat.getColor(context, t.getCourse().getColorRes());

            background.cancelGlow();
            background.setCourseColor(courseColor);

            table.setText(context.getString(R.string.table, t.getTable()));
            course.setText(t.getCourse().getLabel());
            course.setBackgroundTintList(ColorStateList.valueOf(courseColor));

            bindSteps(item);

            if (t.getState() == TicketState.KLAR && t.getDoneAt() != null) {
                servedBox.setVisibility(View.VISIBLE);
                served.setText(context.getString(R.string.served_notified, TimeFormat.time(t.getDoneAt())));
            } else {
                servedBox.setVisibility(View.GONE);
            }

            orderNumber.setText(context.getString(R.string.order_number, t.getOrderId()));
            dishBinder.bind(dishes, t.getDishes());
        }

        private void bindSteps(TicketItem item) {
            steps.removeAllViews();

            if (item.steps.size() <= 1) {
                // Bara en rättgång: "Endast huvudrätt"
                TextView only = stepText(context.getString(R.string.only_course,
                        item.ticket.getCourse().getLabelLower()), R.color.step_single, false);
                steps.addView(only);
                return;
            }

            for (int i = 0; i < item.steps.size(); i++) {
                TicketItem.Step step = item.steps.get(i);
                String label = step.course.getLabel();
                TextView tv;
                switch (step.status) {
                    case DONE:
                        tv = stepText(context.getString(R.string.step_done, label), R.color.step_done, true);
                        break;
                    case CURRENT_DONE:
                        tv = stepText(context.getString(R.string.step_done, label), R.color.ticket_title, true);
                        break;
                    case CURRENT:
                        tv = stepText(context.getString(R.string.step_current, label), R.color.ticket_title, false);
                        break;
                    case LATER:
                    default:
                        tv = stepText(context.getString(R.string.step_later, label), R.color.step_later, false);
                        break;
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = i == 0 ? 0 : Math.round(8 * context.getResources().getDisplayMetrics().density);
                steps.addView(tv, lp);
            }
        }

        private TextView stepText(String text, int colorRes, boolean strike) {
            TextView tv = new TextView(context);
            tv.setText(text);
            tv.setTextSize(14);
            tv.setIncludeFontPadding(false);
            tv.setTypeface(ResourcesCompat.getFont(context, R.font.dm_sans_bold));
            tv.setTextColor(ContextCompat.getColor(context, colorRes));
            if (strike) {
                tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            return tv;
        }
    }
}
