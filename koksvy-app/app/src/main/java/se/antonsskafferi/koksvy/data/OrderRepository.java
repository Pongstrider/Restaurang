package se.antonsskafferi.koksvy.data;

import androidx.lifecycle.LiveData;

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
 *    (Förrätt/Huvudrätt/Efterrätt). Backend (eller den här klassen) delar upp den i en lapp per
 *    rättgång. Första rättgången blir LAGA direkt, resten KOMMANDE.
 *  - När kocken sveper en lapp skickar köket "rättgång klar" tillbaka till servitörens app
 *    och nästa rättgång för samma bord blir LAGA.
 */
public interface OrderRepository {

    /**
     * Alla lappar (alla statusar). ViewModel filtrerar och sorterar.
     *
     * Firebase: lyssna med addSnapshotListener på samlingen "tickets" och posta listan.
     * REST:     hämta GET /tickets vid start och polla, eller kombinera med WebSocket.
     * WebSocket: ta emot "ticket_updated"-meddelanden och uppdatera listan i minnet.
     */
    LiveData<List<Ticket>> getTickets();

    /**
     * Händelse för varje ny beställning – används för rutan "Ny beställning · Bord N".
     *
     * Firebase: DocumentChange.Type.ADDED i samlingen "orders".
     * WebSocket: meddelandet "order_created" från servitörens app.
     */
    LiveData<Order> getNewOrderEvents();

    /**
     * Markerar en rättgång som klar: meddelar serveringen och startar nästa rättgång
     * (KOMMANDE -> LAGA) för samma bord.
     *
     * Firebase: transaktion som sätter state=KLAR/doneAt och nästa lapps state=LAGA/firedAt.
     * REST:     POST /tickets/{ticketId}/done
     * WebSocket: skicka {"type":"course_done","ticketId":...} – servitörens app får beskedet.
     */
    void markCourseDone(String ticketId);
}
