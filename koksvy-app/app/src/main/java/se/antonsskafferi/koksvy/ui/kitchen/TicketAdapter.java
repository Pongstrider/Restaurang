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
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.flexbox.FlexboxLayout;

import java.util.HashSet;
import java.util.Set;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;
import se.antonsskafferi.koksvy.util.TimeFormat;

/** Visar lapparna. Ren vy – all logik ligger i KitchenViewModel. */
public class TicketAdapter extends ListAdapter<TicketItem, TicketAdapter.TicketViewHolder> {

    /** Lappar vars firedAt är yngre än så här får en kort glöd när de dyker upp. */
    private static final long NEW_TICKET_MS = 45_000;

    /** Lappar som redan har glött, så att glöden bara visas en gång. */
    private final Set<String> glowShown = new HashSet<>();

    public TicketAdapter() {
        super(DIFF);
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).ticket.getId().hashCode();
    }

    @NonNull
    @Override
    public TicketViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ticket, parent, false);
        return new TicketViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TicketViewHolder holder, int position) {
        TicketItem item = getItem(position);
        holder.bind(item);

        Ticket t = item.ticket;
        boolean isNew = t.getState() == TicketState.LAGA && t.getFiredAt() != null
                && System.currentTimeMillis() - t.getFiredAt() < NEW_TICKET_MS;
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
        return context.getString(R.string.swipe_done, getItem(position).ticket.getCourse().getLabel());
    }

    public TicketItem itemAt(int position) {
        return getItem(position);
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

    // ---------------------------------------------------------------- DiffUtil

    private static final DiffUtil.ItemCallback<TicketItem> DIFF = new DiffUtil.ItemCallback<TicketItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull TicketItem a, @NonNull TicketItem b) {
            return a.ticket.getId().equals(b.ticket.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull TicketItem a, @NonNull TicketItem b) {
            return a.equals(b);
        }
    };
}
