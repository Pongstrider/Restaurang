package miun.se.restaurang.meny;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class MenyKategori implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String name;
    private final List<MenyRatt> dishes = new ArrayList<>();

    public MenyKategori(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public List<MenyRatt> getDishes() {
        return dishes;
    }
}