package se.storgatan.schema.ui.screens.detail;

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
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.domain.SwapRequest;

public class SwapRequestAdapter extends ListAdapter<SwapRequest, SwapRequestAdapter.ViewHolder> {

    public interface OnAction {
        void onAccept(String requestId);
        void onDecline(String requestId);
    }

    private final OnAction onAction;

    public SwapRequestAdapter(OnAction onAction) {
        super(new DiffUtil.ItemCallback<SwapRequest>() {
            @Override public boolean areItemsTheSame(@NonNull SwapRequest a, @NonNull SwapRequest b) { return a.getId().equals(b.getId()); }
            @Override public boolean areContentsTheSame(@NonNull SwapRequest a, @NonNull SwapRequest b) { return a.equals(b); }
        });
        this.onAction = onAction;
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_swap_request, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SwapRequest item = getItem(position);
        holder.textName.setText(item.getFrom().getName());
        holder.textShift.setText(ShiftFormat.describe(item.getShift()));
        holder.btnAccept.setOnClickListener(v -> onAction.onAccept(item.getId()));
        holder.btnDecline.setOnClickListener(v -> onAction.onDecline(item.getId()));
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView textName, textShift;
        final Button btnAccept, btnDecline;
        ViewHolder(@NonNull View v) {
            super(v);
            textName = v.findViewById(R.id.text_name);
            textShift = v.findViewById(R.id.text_shift);
            btnAccept = v.findViewById(R.id.btn_accept);
            btnDecline = v.findViewById(R.id.btn_decline);
        }
    }
}
