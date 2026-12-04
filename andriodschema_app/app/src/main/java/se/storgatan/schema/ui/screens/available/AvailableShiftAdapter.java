package se.storgatan.schema.ui.screens.available;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import se.storgatan.schema.R;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;

public class AvailableShiftAdapter extends ListAdapter<AvailableShiftItem, AvailableShiftAdapter.ViewHolder> {

    public interface OnTakeClickListener {
        void onTake(String shiftId);
    }

    private final OnTakeClickListener listener;
    private String claimingId;

    public AvailableShiftAdapter(OnTakeClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setClaimingId(String claimingId) {
        if ((this.claimingId == null && claimingId == null)
                || (this.claimingId != null && this.claimingId.equals(claimingId))) return;
        this.claimingId = claimingId;
        notifyDataSetChanged();
    }

    private static final DiffUtil.ItemCallback<AvailableShiftItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<AvailableShiftItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull AvailableShiftItem oldItem, @NonNull AvailableShiftItem newItem) {
                    return oldItem.getShift().getId().equals(newItem.getShift().getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull AvailableShiftItem oldItem, @NonNull AvailableShiftItem newItem) {
                    return oldItem.getShift().getId().equals(newItem.getShift().getId())
                            && oldItem.isConflictsWithMine() == newItem.isConflictsWithMine();
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_available_shift, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AvailableShiftItem item = getItem(position);
        Shift shift = item.getShift();

        holder.textDate.setText(ShiftFormat.longDate(shift.getDate()));
        holder.textTime.setText(ShiftFormat.time(shift.getStart(), shift.getEnd()));

        if (shift.getReleasedBy() != null) {
            holder.textReleasedBy.setText("Släppt av " + shift.getReleasedBy().getName());
            holder.textReleasedBy.setVisibility(View.VISIBLE);
        } else {
            holder.textReleasedBy.setVisibility(View.GONE);
        }

        holder.badgeType.setText(ShiftFormat.type(shift.getType()));

        holder.btnTake.setOnClickListener(null);
        if (item.isConflictsWithMine()) {
            holder.btnTake.setEnabled(false);
            holder.btnTake.setText("Krockar med annat pass");
        } else if (shift.getId().equals(claimingId)) {
            holder.btnTake.setEnabled(false);
            holder.btnTake.setText("Tar passet…");
        } else {
            holder.btnTake.setEnabled(true);
            holder.btnTake.setText("Ta passet");
            holder.btnTake.setOnClickListener(v -> {
                if (listener != null) listener.onTake(shift.getId());
            });
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView textDate, textTime, textReleasedBy, badgeType;
        Button btnTake;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            textDate = itemView.findViewById(R.id.text_date);
            textTime = itemView.findViewById(R.id.text_time);
            textReleasedBy = itemView.findViewById(R.id.text_released_by);
            badgeType = itemView.findViewById(R.id.badge_type);
            btnTake = itemView.findViewById(R.id.btn_take);
        }
    }
}
