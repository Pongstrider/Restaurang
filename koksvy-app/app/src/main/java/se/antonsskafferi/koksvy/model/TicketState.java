package se.antonsskafferi.koksvy.model;

public enum TicketState {
    /** Senare rättgång som inte startat ännu. Visas inte. */
    KOMMANDE,
    /** I kön – visas under "Alla". */
    LAGA,
    /** Klar – visas under "Klara". */
    KLAR
}
