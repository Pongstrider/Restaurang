package miun.se.restaurang;

import java.util.ArrayList;
import java.util.List;

public class Meny {
    private int id;
    private String namn;
    private int pris;
    private String beskrivning = "";
    private String kategori = "";
    private final List<String> stekgrader = new ArrayList<>();
    private final List<String> tillbehor = new ArrayList<>();

    public Meny() {}

    public Meny(int id, String namn, int pris) {
        this.id = id;
        this.namn = namn;
        this.pris = pris;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNamn() { return namn; }
    public void setNamn(String namn) { this.namn = namn; }
    public int getPris() { return pris; }
    public void setPris(int pris) { this.pris = pris; }

    public String getBeskrivning() { return beskrivning; }
    public void setBeskrivning(String beskrivning) { this.beskrivning = beskrivning; }
    public String getKategori() { return kategori; }
    public void setKategori(String kategori) { this.kategori = kategori; }
    public List<String> getStekgrader() { return stekgrader; }
    public List<String> getTillbehor() { return tillbehor; }
}
