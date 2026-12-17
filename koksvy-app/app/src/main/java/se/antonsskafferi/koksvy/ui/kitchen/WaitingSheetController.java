package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.R;

/**
 * Bottenarket "Väntande rätter" som öppnas från fliken "Väntar".
 * Visar bara VANTAR-lappar (nedkylning), sorterade på releaseAt. KOMMANDE-lappar visas inte.
 * De enda manuella kontrollerna i köket finns här: håll fingret på en rad (eller tryck på ⋯)
 * för Skicka nu / Fördröj 5 min / Pausa / Återuppta.
 */
final class WaitingSheetController {

    interface Actions {
        void fireNow(String ticketId);
        void delay(String ticketId);
        void setHeld(String ticketId, boolean held);
    }

    private static final long MINUTE_MS = 60_000L;

    private static final int MENU_FIRE_NOW = 1;
    private static final int MENU_DELAY = 2;
    private static final int MENU_HOLD = 3;

    private final Context context;
    private final Actions actions;
    private final int delayMinutes;

    @Nullable private BottomSheetDialog dialog;
    private LinearLayout list;
    private View empty;

    /** Radernas vyer per lapp-id, så att raderna uppdateras på plats varje sekund. */
    private final Map<String, View> rowViews = new HashMap<>();
    /** Senaste raderna per lapp-id, för menyn. */
    private final Map<String, WaitingRow> rows = new HashMap<>();

    @Nullable private PopupMenu popup;
    @Nullable private String popupTicketId;

    private List<WaitingRow> lastRows = new ArrayList<>();

    WaitingSheetController(Context context, int delayMinutes, Actions actions) {
        this.context = context;
        this.delayMinutes = delayMinutes;
        this.actions = actions;
    }

    boolean isShowing() {
        return dialog != null && dialog.isShowing();
    }

    void show() {
        if (isShowing()) return;
        View content = LayoutInflater.from(context).inflate(R.layout.sheet_waiting, null, false);
        list = content.findViewById(R.id.waiting_list);
        empty = content.findViewById(R.id.waiting_empty);
        rowViews.clear();

        BottomSheetDialog d = new BottomSheetDialog(context);
        d.setContentView(content);
        d.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        d.getBehavior().setSkipCollapsed(true);
        d.setOnDismissListener(x -> {
            dismissPopup();
            rowViews.clear();
            dialog = null;
        });
        dialog = d;
        bindRows(lastRows);
        d.show();
    }

    void dismiss() {
        dismissPopup();
        if (dialog != null) dialog.dismiss();
    }

    /** Ny lista med väntande rader (anropas vid varje ändring och varje sekund). */
    void update(List<WaitingRow> newRows) {
        lastRows = newRows;
        if (isShowing()) bindRows(newRows);
    }

    // ---------------------------------------------------------------- Rader

    private void bindRows(List<WaitingRow> newRows) {
        rows.clear();
        List<View> views = new ArrayList<>();
        Map<String, View> keep = new HashMap<>();

        for (WaitingRow row : newRows) {
            rows.put(row.ticketId, row);
            View v = rowViews.get(row.ticketId);
            if (v == null) v = createRow(row.ticketId);
            keep.put(row.ticketId, v);
            bindRow(v, row);
            views.add(v);
        }
        rowViews.clear();
        rowViews.putAll(keep);

        syncChildren(list, views);
        empty.setVisibility(views.isEmpty() ? View.VISIBLE : View.GONE);

        // Lappen i menyn har släppts eller tagits bort (t.ex. avbeställd): stäng menyn.
        if (popupTicketId != null && !rows.containsKey(popupTicketId)) dismissPopup();
    }

    /** Byter barnen bara om ordningen ändrats, så att raderna inte flimrar varje sekund. */
    private static void syncChildren(LinearLayout parent, List<View> wanted) {
        boolean same = parent.getChildCount() == wanted.size();
        for (int i = 0; same && i < wanted.size(); i++) {
            same = parent.getChildAt(i) == wanted.get(i);
        }
        if (same) return;
        parent.removeAllViews();
        for (View v : wanted) {
            if (v.getParent() instanceof LinearLayout) ((LinearLayout) v.getParent()).removeView(v);
            parent.addView(v);
        }
    }

    private View createRow(String ticketId) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_waiting, list, false);
        v.setOnLongClickListener(x -> {
            showMenu(x, ticketId);
            return true;
        });
        v.findViewById(R.id.button_waiting_more).setOnClickListener(x -> showMenu(x, ticketId));
        return v;
    }

    private void bindRow(View v, WaitingRow row) {
        TextView title = v.findViewById(R.id.text_waiting_title);
        title.setText(context.getString(R.string.waiting_row_title, row.table, row.course.getLabel()));

        TextView remaining = v.findViewById(R.id.text_waiting_remaining);
        if (row.held) {
            remaining.setText(R.string.waiting_held);
            remaining.setTextColor(ContextCompat.getColor(context, R.color.waiting_held));
        } else {
            remaining.setText(remainingText(row.remainingMs));
            remaining.setTextColor(ContextCompat.getColor(context, R.color.brand_dark));
        }

        LinearProgressIndicator progress = v.findViewById(R.id.progress_waiting);
        progress.setProgressCompat(Math.round(row.progress() * 1000), false);
    }

    /** "om 6 min", under en minut "om 40 s". */
    private String remainingText(long ms) {
        if (ms <= 0) return context.getString(R.string.waiting_now);
        if (ms < MINUTE_MS) return context.getString(R.string.waiting_in_sec, (int) Math.ceil(ms / 1000.0));
        return context.getString(R.string.waiting_in_min, (int) Math.ceil(ms / (double) MINUTE_MS));
    }

    // ---------------------------------------------------------------- Meny

    private void showMenu(View anchor, String ticketId) {
        WaitingRow row = rows.get(ticketId);
        if (row == null) return;
        dismissPopup();

        PopupMenu menu = new PopupMenu(context, anchor);
        Menu m = menu.getMenu();
        m.add(Menu.NONE, MENU_FIRE_NOW, 0, R.string.action_fire_now);
        m.add(Menu.NONE, MENU_DELAY, 1, context.getString(R.string.action_delay, delayMinutes));
        m.add(Menu.NONE, MENU_HOLD, 2, row.held ? R.string.action_resume : R.string.action_hold);
        menu.setOnMenuItemClickListener(item -> {
            // Schemaläggaren ignorerar själv lappar som redan släppts.
            WaitingRow current = rows.get(ticketId);
            switch (item.getItemId()) {
                case MENU_FIRE_NOW:
                    actions.fireNow(ticketId);
                    return true;
                case MENU_DELAY:
                    actions.delay(ticketId);
                    return true;
                case MENU_HOLD:
                    if (current != null) actions.setHeld(ticketId, !current.held);
                    return true;
                default:
                    return false;
            }
        });
        menu.setOnDismissListener(x -> {
            if (popup == menu) {
                popup = null;
                popupTicketId = null;
            }
        });
        popup = menu;
        popupTicketId = ticketId;
        menu.show();
    }

    private void dismissPopup() {
        PopupMenu p = popup;
        popup = null;
        popupTicketId = null;
        if (p != null) p.dismiss();
    }
}
