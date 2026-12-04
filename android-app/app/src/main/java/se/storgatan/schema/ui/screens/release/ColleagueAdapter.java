package se.storgatan.schema.ui.screens.release;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import se.storgatan.schema.R;
import se.storgatan.schema.domain.Employee;

public class ColleagueAdapter extends ListAdapter<Employee, ColleagueAdapter.ViewHolder> {
    public interface OnSelect { void onSelect(String employeeId); }

    private final OnSelect onSelect;
    private String selectedId;

    public ColleagueAdapter(OnSelect onSelect) {
        super(new DiffUtil.ItemCallback<Employee>() {
            @Override public boolean areItemsTheSame(@NonNull Employee a, @NonNull Employee b) {
                return a.getId().equals(b.getId());
            }
            @Override public boolean areContentsTheSame(@NonNull Employee a, @NonNull Employee b) {
                return a.equals(b);
            }
        });
        this.onSelect = onSelect;
    }

    public void setSelectedId(String id) {
        selectedId = id;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_colleague_radio, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Employee employee = getItem(position);
        holder.radio.setText(employee.getName());
        holder.radio.setChecked(employee.getId().equals(selectedId));
        holder.radio.setOnClickListener(v -> onSelect.onSelect(employee.getId()));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final RadioButton radio;
        ViewHolder(@NonNull View view) {
            super(view);
            radio = view.findViewById(R.id.radio_colleague);
        }
    }
}
