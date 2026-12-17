package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.flexbox.FlexboxLayout;

import java.util.List;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.model.Dish;
import se.antonsskafferi.koksvy.model.Portion;

/**
 * Bygger lappens högra kolumn: en ruta per rätt i ett rutnät med två kolumner när
 * det får plats (minsta bredd 300dp per ruta, annars en per rad).
 */
final class DishViewBinder {

    private final LayoutInflater inflater;
    private final Context context;
    private final int minDishWidth;
    private final int rowGap;
    private final int groupGap;

    DishViewBinder(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.minDishWidth = context.getResources().getDimensionPixelSize(R.dimen.dish_min_width);
        this.rowGap = dp(8);
        this.groupGap = dp(10);
    }

    void bind(FlexboxLayout container, List<Dish> dishes) {
        container.removeAllViews();
        for (Dish dish : dishes) {
            View dishView = inflater.inflate(R.layout.item_dish, container, false);

            FlexboxLayout.LayoutParams lp = new FlexboxLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setFlexBasisPercent(0.45f);   // två per rad …
            lp.setFlexGrow(1f);              // … som fyller ut raden
            lp.setMinWidth(minDishWidth);    // men aldrig smalare än ca 300dp
            dishView.setLayoutParams(lp);

            TextView quantity = dishView.findViewById(R.id.text_quantity);
            TextView name = dishView.findViewById(R.id.text_dish_name);
            LinearLayout details = dishView.findViewById(R.id.details_container);

            quantity.setText(context.getString(R.string.quantity, dish.getQuantity()));
            name.setText(nameWithOptions(dish));
            bindDetails(details, dish);

            container.addView(dishView);
        }
    }

    /** Rättens namn, och stekgrad/tillbehör (om de finns) på en mindre rad under namnet. */
    private CharSequence nameWithOptions(Dish dish) {
        String options = dish.getOptions();
        if (options == null || options.trim().isEmpty()) return dish.getName();
        SpannableStringBuilder text = new SpannableStringBuilder(dish.getName()).append('\n');
        int start = text.length();
        text.append(options);
        text.setSpan(new RelativeSizeSpan(0.75f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(context, R.color.brand)),
                start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private void bindDetails(LinearLayout details, Dish dish) {
        details.removeAllViews();
        List<Portion> changed = dish.getChangedPortions();

        if (changed.isEmpty()) {
            // Inga önskemål eller allergier
            add(details, inflater.inflate(R.layout.view_no_changes, details, false), 0);
            return;
        }

        if (dish.getQuantity() <= 1) {
            // En portion: raderna direkt
            addPortionRows(details, changed.get(0), true);
            return;
        }

        // Flera portioner: en grupp per portion med ändringar …
        boolean first = true;
        for (Portion portion : changed) {
            View group = inflater.inflate(R.layout.view_portion_group, details, false);
            TextView pill = group.findViewById(R.id.text_pill);
            pill.setText(context.getString(R.string.quantity, 1));
            LinearLayout rows = group.findViewById(R.id.rows_container);
            addPortionRows(rows, portion, false);
            add(details, group, first ? 0 : groupGap);
            first = false;
        }

        // … och en streckad grupp för de som är utan ändringar.
        int unchanged = dish.getQuantity() - changed.size();
        if (unchanged > 0) {
            View group = inflater.inflate(R.layout.view_unchanged_group, details, false);
            TextView pill = group.findViewById(R.id.text_pill);
            pill.setText(context.getString(R.string.quantity, unchanged));
            add(details, group, groupGap);
        }
    }

    /** Allergi först (ska alltid synas tydligt), sedan önskemål. */
    private void addPortionRows(LinearLayout parent, Portion portion, boolean firstWithoutGap) {
        boolean first = firstWithoutGap;
        if (portion.hasAllergy()) {
            View row = inflater.inflate(R.layout.view_allergy_row, parent, false);
            ((TextView) row.findViewById(R.id.text_row))
                    .setText(context.getString(R.string.allergy, portion.getAllergy()));
            add(parent, row, first ? 0 : rowGap);
            first = false;
        }
        if (portion.hasNote()) {
            View row = inflater.inflate(R.layout.view_note_row, parent, false);
            ((TextView) row.findViewById(R.id.text_row)).setText(portion.getNote());
            add(parent, row, first ? 0 : rowGap);
        }
    }

    private static void add(LinearLayout parent, View child, int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        parent.addView(child, lp);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
