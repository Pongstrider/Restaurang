package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Order;

/** Små rutor "Ny beställning · Bord N" nere till höger. Visas i 5 s, högst 3 staplade. */
final class NewOrderToastController {

    private static final long SHOW_MS = 5_000;
    private static final int MAX_TOASTS = 3;

    private final LinearLayout container;
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());

    NewOrderToastController(LinearLayout container) {
        this.container = container;
        this.context = container.getContext();
    }

    void show(Order order) {
        // Högst 3: ta bort den äldsta (överst) om det redan finns 3.
        while (container.getChildCount() >= MAX_TOASTS) {
            container.removeViewAt(0);
        }

        View toast = LayoutInflater.from(context).inflate(R.layout.item_new_order, container, false);
        ((TextView) toast.findViewById(R.id.text_toast_title))
                .setText(context.getString(R.string.new_order_title, order.getTable()));
        ((TextView) toast.findViewById(R.id.text_toast_body)).setText(describe(order));

        Runnable dismiss = () -> container.removeView(toast);
        toast.findViewById(R.id.button_toast_close).setOnClickListener(v -> {
            handler.removeCallbacks(dismiss);
            dismiss.run();
        });

        container.addView(toast);
        handler.postDelayed(dismiss, SHOW_MS);
    }

    void clear() {
        handler.removeCallbacksAndMessages(null);
        container.removeAllViews();
    }

    /**
     * En rättgång: "Bara huvudrätt – direkt in i kön".
     * Flera: "Förrätt till kön, huvudrätt och efterrätt senare".
     */
    private String describe(Order order) {
        List<Course> courses = order.getCourses();
        if (courses.size() <= 1) {
            String label = courses.isEmpty() ? "" : courses.get(0).getLabelLower();
            return context.getString(R.string.new_order_single, label);
        }
        StringBuilder later = new StringBuilder();
        for (int i = 1; i < courses.size(); i++) {
            if (i > 1) {
                later.append(i == courses.size() - 1 ? " " + context.getString(R.string.and) + " " : ", ");
            }
            later.append(courses.get(i).getLabelLower());
        }
        return context.getString(R.string.new_order_multi, courses.get(0).getLabel(), later.toString());
    }
}
