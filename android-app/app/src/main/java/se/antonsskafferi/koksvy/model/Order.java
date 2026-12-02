package se.antonsskafferi.koksvy.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * En beställning från ett bord, som servitörens app skickar.
 * Varje rätt hör till en rättgång; köket delar upp beställningen i en lapp per rättgång.
 */
public final class Order {

    private final int orderId;
    private final int table;
    private final long orderedAt;
    /** EnumMap => alltid i ordningen Förrätt, Huvudrätt, Efterrätt. */
    private final Map<Course, List<Dish>> dishesByCourse;

    public Order(int orderId, int table, long orderedAt, Map<Course, List<Dish>> dishesByCourse) {
        this.orderId = orderId;
        this.table = table;
        this.orderedAt = orderedAt;
        EnumMap<Course, List<Dish>> copy = new EnumMap<>(Course.class);
        for (Map.Entry<Course, List<Dish>> e : dishesByCourse.entrySet()) {
            if (e.getValue() != null && !e.getValue().isEmpty()) {
                copy.put(e.getKey(), Collections.unmodifiableList(new ArrayList<>(e.getValue())));
            }
        }
        this.dishesByCourse = Collections.unmodifiableMap(copy);
    }

    public int getOrderId() { return orderId; }
    public int getTable() { return table; }
    public long getOrderedAt() { return orderedAt; }
    public Map<Course, List<Dish>> getDishesByCourse() { return dishesByCourse; }

    /** Rättgångarna gästerna faktiskt beställt, i fast ordning. */
    public List<Course> getCourses() {
        return new ArrayList<>(dishesByCourse.keySet());
    }
}
