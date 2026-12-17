package miun.se.restaurang.dto;

import java.util.List;

public class MarkReadRequest {
    private List<String> ids;

    public MarkReadRequest() {}

    public List<String> getIds() { return ids; }
    public void setIds(List<String> ids) { this.ids = ids; }
}
