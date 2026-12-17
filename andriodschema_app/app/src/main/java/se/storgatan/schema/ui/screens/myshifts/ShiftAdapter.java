package se.storgatan.schema.ui.screens.myshifts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import se.storgatan.schema.R;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;

public class ShiftAdapter extends ListAdapter<Shift, RecyclerView.ViewHolder> {
    private static final int TYPE_NEXT = 0;
    private static final int TYPE_NORMAL = 1;
    private final boolean showNextCard;
    private final OnShiftClickListener listener;

    public interface OnShiftClickListener { void onShiftClick(String shiftId); }

    public ShiftAdapter(boolean showNextCard, OnShiftClickListener listener) {
        super(DIFF);
        this.showNextCard = showNextCard;
        this.listener = listener;
    }

    @Override public int getItemViewType(int position) {
        return showNextCard && position == 0 ? TYPE_NEXT : TYPE_NORMAL;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        int layout = type == TYPE_NEXT ? R.layout.item_shift_next : R.layout.item_shift_list;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new ShiftHolder(view, type == TYPE_NEXT);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ShiftHolder shiftHolder = (ShiftHolder) holder;
        Shift shift = getItem(position);
        shiftHolder.date.setText(ShiftFormat.longDate(shift.getDate()));
        shiftHolder.time.setText(ShiftFormat.time(shift.getStart(), shift.getEnd()));
        shiftHolder.type.setText(ShiftFormat.type(shift.getType()));
        if (shiftHolder.released != null) {
            shiftHolder.released.setVisibility(shift.isReleased() ? View.VISIBLE : View.GONE);
        }
        holder.itemView.setOnClickListener(v -> {
            int current = holder.getAdapterPosition();
            if (current != RecyclerView.NO_POSITION && listener != null) {
                listener.onShiftClick(getItem(current).getId());
            }
        });
    }

    private static final class ShiftHolder extends RecyclerView.ViewHolder {
        final TextView date;
        final TextView time;
        final TextView type;
        final TextView released;

        ShiftHolder(View view, boolean next) {
            super(view);
            date = view.findViewById(R.id.text_date);
            time = view.findViewById(R.id.text_time);
            type = view.findViewById(R.id.badge_type);
            released = next ? null : view.findViewById(R.id.badge_released);
        }
    }

    private static final DiffUtil.ItemCallback<Shift> DIFF = new DiffUtil.ItemCallback<Shift>() {
        @Override public boolean areItemsTheSame(@NonNull Shift a, @NonNull Shift b) {
            return a.getId().equals(b.getId());
        }
        @Override public boolean areContentsTheSame(@NonNull Shift a, @NonNull Shift b) {
            return a.equals(b);
        }
    };
}
