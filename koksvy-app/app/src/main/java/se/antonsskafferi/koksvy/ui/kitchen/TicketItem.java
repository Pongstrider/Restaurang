package se.antonsskafferi.koksvy.ui.kitchen;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Ticket;

/** En lapp som den visas i listan: lappen + stegen för bordets alla rättgångar. */
public final class TicketItem {

    public enum StepStatus {
        /** Annan rättgång som är klar: "✓ Förrätt", grön, genomstruken. */
        DONE,
        /** Den här lappens rättgång, i kön: "● Huvudrätt". */
        CURRENT,
        /** Den här lappens rättgång, klar (fliken Klara): "✓ Huvudrätt", mörk, genomstruken. */
        CURRENT_DONE,
        /** Senare rättgång: "○ Efterrätt", grå. */
        LATER
    }

    public static final class Step {
        public final Course course;
        public final StepStatus status;

        public Step(Course course, StepStatus status) {
            this.course = course;
            this.status = status;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Step)) return false;
            Step s = (Step) o;
            return course == s.course && status == s.status;
        }

        @Override
        public int hashCode() {
            return Objects.hash(course, status);
        }
    }

    public final Ticket ticket;
    /** Alla rättgångar bordet beställt, i fast ordning. Ett element = "Endast huvudrätt". */
    public final List<Step> steps;

    public TicketItem(Ticket ticket, List<Step> steps) {
        this.ticket = ticket;
        this.steps = Collections.unmodifiableList(steps);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TicketItem)) return false;
        TicketItem t = (TicketItem) o;
        return ticket.equals(t.ticket) && steps.equals(t.steps);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ticket, steps);
    }
}
