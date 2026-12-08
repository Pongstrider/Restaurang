package se.antonsskafferi.koksvy.ui.kitchen;

import java.util.Collections;
import java.util.List;

/** Allt köksskärmen behöver för att rita listan, verktygsraden och bottenarket "Väntar". */
public final class KitchenUiState {

    public enum Tab { ALLA, KLARA }

    public final Tab tab;
    /** Lapparna för vald flik, redan filtrerade och sorterade. */
    public final List<TicketItem> items;
    /** Antal LAGA. */
    public final int activeCount;
    /** Antal KLAR. */
    public final int doneCount;
    /** Antal VANTAR (nedkylning). KOMMANDE räknas inte. */
    public final int waitingCount;
    /** VANTAR-lapparna (nedkylning) sorterade på releaseAt. */
    public final List<WaitingRow> waiting;
    /** När listan senast uppdaterades (epoch ms). */
    public final long lastUpdated;

    public KitchenUiState(Tab tab, List<TicketItem> items, int activeCount, int doneCount,
                          List<WaitingRow> waiting, long lastUpdated) {
        this.tab = tab;
        this.items = Collections.unmodifiableList(items);
        this.activeCount = activeCount;
        this.doneCount = doneCount;
        this.waiting = Collections.unmodifiableList(waiting);
        this.waitingCount = waiting.size();
        this.lastUpdated = lastUpdated;
    }
}
