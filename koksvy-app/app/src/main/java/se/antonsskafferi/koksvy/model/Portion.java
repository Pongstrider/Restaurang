package se.antonsskafferi.koksvy.model;

import androidx.annotation.Nullable;

import java.util.Objects;

/** Önskemål och/eller allergi för EN portion. Båda fälten är valfria. */
public final class Portion {

    @Nullable private final String note;
    @Nullable private final String allergy;

    public Portion(@Nullable String note, @Nullable String allergy) {
        this.note = note;
        this.allergy = allergy;
    }

    public static Portion note(String note) {
        return new Portion(note, null);
    }

    public static Portion allergy(String allergy) {
        return new Portion(null, allergy);
    }

    @Nullable
    public String getNote() {
        return note;
    }

    @Nullable
    public String getAllergy() {
        return allergy;
    }

    public boolean hasNote() {
        return note != null && !note.trim().isEmpty();
    }

    public boolean hasAllergy() {
        return allergy != null && !allergy.trim().isEmpty();
    }

    /** true om portionen har något önskemål eller någon allergi. */
    public boolean hasChanges() {
        return hasNote() || hasAllergy();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Portion)) return false;
        Portion p = (Portion) o;
        return Objects.equals(note, p.note) && Objects.equals(allergy, p.allergy);
    }

    @Override
    public int hashCode() {
        return Objects.hash(note, allergy);
    }
}
