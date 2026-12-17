package miun.se.restaurang.meny;

import java.io.Serializable;

public class MenyOption implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final String name;

    public MenyOption(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}