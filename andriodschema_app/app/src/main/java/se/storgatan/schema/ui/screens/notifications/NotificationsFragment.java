package se.storgatan.schema.ui.screens.notifications;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.domain.SwapRequest;

@AndroidEntryPoint
public class NotificationsFragment extends Fragment {
    private NotificationsViewModel viewModel;
    private NotificationsAdapter adapter;
    private String lastError;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(NotificationsViewModel.class);

        RecyclerView recycler = view.findViewById(R.id.recycler_notifications);
        SwipeRefreshLayout refresh = view.findViewById(R.id.swipe_refresh);
        View progress = view.findViewById(R.id.progress);
        View empty = view.findViewById(R.id.empty_view);

        adapter = new NotificationsAdapter(requireContext(),
                viewModel::acceptSwap, viewModel::declineSwap);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        refresh.setOnRefreshListener(viewModel::refresh);

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            refresh.setRefreshing(state.isRefreshing());
            progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            boolean hasContent = !state.getNotifications().isEmpty() || !state.getSwaps().isEmpty();
            empty.setVisibility(!state.isLoading() && !hasContent ? View.VISIBLE : View.GONE);
            recycler.setVisibility(hasContent ? View.VISIBLE : View.GONE);

            List<Object> rows = new ArrayList<>();
            if (!state.getSwaps().isEmpty()) {
                rows.add("Bytesförfrågningar");
                rows.addAll(state.getSwaps());
            }
            if (!state.getNotifications().isEmpty()) {
                rows.add("Alla notiser");
                rows.addAll(state.getNotifications());
            }
            adapter.submitList(rows, state.getProcessingSwapId());

            if (state.getError() != null && !state.getError().equals(lastError)) {
                lastError = state.getError();
                Snackbar.make(view, state.getError(), Snackbar.LENGTH_LONG).show();
            } else if (state.getError() == null) {
                lastError = null;
            }
        });
    }

    private static final class NotificationsAdapter
            extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int HEADER = 0;
        private static final int SWAP = 1;
        private static final int NOTIFICATION = 2;

        interface SwapAction { void run(String swapId); }

        private final LayoutInflater inflater;
        private final SwapAction accept;
        private final SwapAction decline;
        private List<Object> rows = new ArrayList<>();
        private String processingSwapId;

        NotificationsAdapter(android.content.Context context, SwapAction accept, SwapAction decline) {
            this.inflater = LayoutInflater.from(context);
            this.accept = accept;
            this.decline = decline;
        }

        void submitList(List<Object> rows, String processingSwapId) {
            this.rows = new ArrayList<>(rows);
            this.processingSwapId = processingSwapId;
            notifyDataSetChanged();
        }

        @Override public int getItemViewType(int position) {
            Object row = rows.get(position);
            if (row instanceof String) return HEADER;
            if (row instanceof SwapRequest) return SWAP;
            return NOTIFICATION;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            if (type == HEADER) {
                TextView header = new TextView(parent.getContext());
                header.setTextSize(18);
                header.setTextColor(parent.getContext().getColor(R.color.on_background));
                header.setTypeface(null, android.graphics.Typeface.BOLD);
                int horizontal = (int) (parent.getResources().getDisplayMetrics().density * 2);
                header.setPadding(horizontal, horizontal * 5, horizontal, horizontal * 2);
                return new HeaderHolder(header);
            }
            int layout = type == SWAP ? R.layout.item_swap_request : R.layout.item_notification;
            return new RowHolder(inflater.inflate(layout, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Object row = rows.get(position);
            if (holder instanceof HeaderHolder) {
                ((HeaderHolder) holder).title.setText((String) row);
            } else if (row instanceof SwapRequest) {
                bindSwap((RowHolder) holder, (SwapRequest) row);
            } else {
                bindNotification((RowHolder) holder, (Notification) row);
            }
        }

        private void bindSwap(RowHolder holder, SwapRequest swap) {
            TextView name = holder.itemView.findViewById(R.id.text_name);
            TextView shift = holder.itemView.findViewById(R.id.text_shift);
            View acceptButton = holder.itemView.findViewById(R.id.btn_accept);
            View declineButton = holder.itemView.findViewById(R.id.btn_decline);

            name.setText(swap.getFrom().getName() + " vill ge dig ett pass");
            String description = ShiftFormat.describe(swap.getShift());
            if (swap.getShift().getReleaseReason() != null
                    && !swap.getShift().getReleaseReason().isEmpty()) {
                description += " · ”" + swap.getShift().getReleaseReason() + "”";
            }
            shift.setText(description);
            boolean processing = swap.getId().equals(processingSwapId);
            acceptButton.setEnabled(!processing);
            declineButton.setEnabled(!processing);
            acceptButton.setOnClickListener(v -> accept.run(swap.getId()));
            declineButton.setOnClickListener(v -> decline.run(swap.getId()));
        }

        private void bindNotification(RowHolder holder, Notification notification) {
            TextView title = holder.itemView.findViewById(R.id.text_title);
            TextView body = holder.itemView.findViewById(R.id.text_body);
            TextView time = holder.itemView.findViewById(R.id.text_time);
            View unread = holder.itemView.findViewById(R.id.indicator_unread);

            title.setText(notification.getTitle());
            body.setText(notification.getBody());
            time.setText(ShiftFormat.relative(notification.getCreatedAt(), java.time.Instant.now()));
            unread.setVisibility(notification.isRead() ? View.GONE : View.VISIBLE);
            holder.itemView.setAlpha(notification.isRead() ? 0.65f : 1f);
        }

        @Override public int getItemCount() { return rows.size(); }

        private static final class HeaderHolder extends RecyclerView.ViewHolder {
            final TextView title;
            HeaderHolder(TextView title) {
                super(title);
                this.title = title;
            }
        }
        private static final class RowHolder extends RecyclerView.ViewHolder {
            RowHolder(View view) { super(view); }
        }
    }
}
