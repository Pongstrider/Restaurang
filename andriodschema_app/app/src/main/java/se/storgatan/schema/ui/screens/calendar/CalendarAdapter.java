package se.storgatan.schema.ui.screens.calendar;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import se.storgatan.schema.R;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.domain.ShiftType;

public final class CalendarAdapter extends RecyclerView.Adapter<CalendarAdapter.DayHolder> {
    public interface OnDayClickListener {
        void onDayClick(CalendarDay day);
    }

    private final OnDayClickListener listener;
    private List<CalendarDay> days = Collections.emptyList();

    public CalendarAdapter(OnDayClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<CalendarDay> days) {
        this.days = new ArrayList<>(days);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DayHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_day, parent, false);
        return new DayHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DayHolder holder, int position) {
        CalendarDay day = days.get(position);
        Context context = holder.itemView.getContext();

        holder.number.setText(String.valueOf(day.getDayOfMonth()));
        holder.number.setBackgroundResource(day.isSelected()
                ? R.drawable.bg_calendar_selected
                : day.isToday() ? R.drawable.bg_calendar_today : android.R.color.transparent);
        int color = day.isSelected()
                ? R.color.on_accent
                : day.isCurrentMonth() ? R.color.on_background : R.color.text_muted;
        holder.number.setTextColor(ContextCompat.getColor(context, color));
        holder.itemView.setContentDescription(
                holder.itemView.getResources().getString(R.string.calendar_day_accessibility,
                        ShiftFormat.longDate(day.getDate()),
                        day.getShifts().size()));
        holder.itemView.setSelected(day.isSelected());
        holder.itemView.setOnClickListener(v -> listener.onDayClick(day));

        holder.dots.removeAllViews();
        int maxDots = Math.min(day.getShifts().size(), 3);
        for (int i = 0; i < maxDots; i++) {
            Shift shift = day.getShifts().get(i);
            View dot = new View(context);
            int size = dp(context, 4);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(dp(context, 1), 0, dp(context, 1), 0);
            dot.setLayoutParams(params);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            background.setColor(ContextCompat.getColor(context,
                    shift.getType() == ShiftType.LUNCH ? R.color.lunch_text : R.color.accent));
            dot.setBackground(background);
            holder.dots.addView(dot);
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    @Override
    public int getItemCount() {
        return days.size();
    }

    static final class DayHolder extends RecyclerView.ViewHolder {
        final TextView number;
        final LinearLayout dots;

        DayHolder(View view) {
            super(view);
            number = view.findViewById(R.id.text_day);
            dots = view.findViewById(R.id.dot_container);
        }
    }
}
