package se.antonsskafferi.koksvy.model;

import androidx.annotation.ColorRes;

import java.util.Locale;

import se.antonsskafferi.koksvy.R;

/** Rättgång. Ordningen i enumen är den fasta serveringsordningen. */
public enum Course {
    FORRATT("Förrätt", R.color.course_forratt),
    HUVUDRATT("Huvudrätt", R.color.course_huvudratt),
    EFTERRATT("Efterrätt", R.color.course_efterratt);

    private static final Locale SWEDISH = new Locale("sv", "SE");

    private final String label;
    @ColorRes private final int colorRes;

    Course(String label, @ColorRes int colorRes) {
        this.label = label;
        this.colorRes = colorRes;
    }

    /** "Förrätt", "Huvudrätt", "Efterrätt". */
    public String getLabel() {
        return label;
    }

    /** "förrätt", "huvudrätt", "efterrätt" – för löpande text. */
    public String getLabelLower() {
        return label.toLowerCase(SWEDISH);
    }

    @ColorRes
    public int getColorRes() {
        return colorRes;
    }
}
