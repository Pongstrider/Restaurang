package se.antonsskafferi.koksvy.data;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Ticket;

/**
 * Köksvyns enda källa till data. UI:t pratar bara med KitchenViewModel, som pratar med det här
 * interfacet. För att gå från mock till riktig backend skapar man en ny implementation
 * (t.ex. FirebaseOrderRepository, RestOrderRepository eller WebSocketOrderRepository)
 * och byter den i {@link RepositoryProvider} – inget i UI:t behöver ändras.
 *
 * Dataflöde med riktig backend:
 *  - Servitörens app skickar en beställning där varje rätt har en rättgång
 *    (Förrätt/Huvudrätt/Efterrätt). Den delas upp i en lapp per rättgång. Första beställda
 *    rättgången blir LAGA direkt, resten KOMMANDE.
 *  - När kocken sveper en lapp skickas "rättgång klar" tillbaka till servitörens app. Bordets
 *    nästa rättgång blir VANTAR (nedkylning) till releaseAt och kommer sedan in överst i
 *    aktiva kön som LAGA.
 *  - I dag räknar {@link se.antonsskafferi.koksvy.schedule.CourseScheduler} ut nedkylningen
 *    lokalt. I framtiden ska backend äga nedkylningen och kön (releaseAt, held, låsta kort) så
 *    att alla enheter är överens; alla tider är absoluta tidsstämplar så att kön går att
 *    återskapa efter en omstart.
 */
public interface OrderRepository {

    /**
     * Alla lappar (alla statusar). ViewModel filtrerar.
     *
     * Firebase: lyssna med addSnapshotListener på samlingen "tickets" och posta listan.
     * REST:     hämta GET /tickets vid start och polla, eller kombinera med WebSocket.
     * WebSocket: ta emot "ticket_updated"-meddelanden och uppdatera listan i minnet.
     */
    LiveData<List<Ticket>> getTickets();

    /** LAGA-lapparna i exakt den ordning köket ska laga dem (aktiva kön). */
    LiveData<List<Ticket>> getActiveTickets();

    /** VANTAR-lappar (nedkylning) sorterade på releaseAt. KOMMANDE-lappar ingår inte. */
    LiveData<List<Ticket>> getWaitingTickets();

    /**
     * Händelse för varje ny beställning – används för rutan "Ny beställning · Bord N".
     *
     * Firebase: DocumentChange.Type.ADDED i samlingen "orders".
     * WebSocket: meddelandet "order_created" från servitörens app.
     */
    LiveData<Order> getNewOrderEvents();

    /**
     * Markerar en rättgång som klar: meddelar serveringen och startar nedkylningen för samma
     * bords nästa rättgång (KOMMANDE -> VANTAR).
     *
     * Firebase: transaktion som sätter state=KLAR/doneAt och nästa lapps state=VANTAR/releaseAt.
     * REST:     POST /tickets/{ticketId}/done
     * WebSocket: skicka {"type":"course_done","ticketId":...} – servitörens app får beskedet.
     *
     * @return false om lappen inte var LAGA (t.ex. dubbelsvep) – då ändras inget.
     */
    boolean markCourseDone(String ticketId);

    /** "Skicka nu": en VANTAR-lapp går direkt till LAGA, överst i kön. */
    void fireNow(String ticketId);

    /** "Fördröj 5 min": skjuter fram en VANTAR-lapps releaseAt. */
    void delay(String ticketId);

    /** "Pausa" / "Återuppta" en VANTAR-lapp. */
    void setHeld(String ticketId, boolean held);

    /**
     * Kocken har dragit en LAGA-lapp till plats toIndex i aktiva kön. Den nya ordningen låses.
     *
     * @return false om lappen inte var LAGA – då ändras inget.
     */
    boolean moveTicket(String ticketId, int toIndex);

    /**
     * true = backend svarar, false = ingen anslutning till servern (offline-bannern visas).
     * Mocken har ingen server och är alltid "ansluten".
     */
    default LiveData<Boolean> getServerConnection() {
        return new MutableLiveData<>(true);
    }
}
