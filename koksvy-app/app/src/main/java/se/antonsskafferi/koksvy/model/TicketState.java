package se.antonsskafferi.koksvy.model;

/**
 * Lappens status. Väntekön består av KOMMANDE (del 1) och VANTAR (del 2), aktiva kön är LAGA.
 */
public enum TicketState {
    /** Senare rättgång som väntar på att föregående rättgång blir klar. Visas inte i Alla. */
    KOMMANDE,
    /**
     * Föregående rättgång är klar och den här väntar (nedkylning) till {@code releaseAt}.
     * Visas inte i Alla.
     */
    VANTAR,
    /** I aktiva kön – visas under "Alla". */
    LAGA,
    /** Klar – visas under "Klara". */
    KLAR
}
