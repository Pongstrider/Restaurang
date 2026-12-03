package miun.se.restaurang;

public class Meny
{
    private int id;
    private String namn;
    private int pris;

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
}