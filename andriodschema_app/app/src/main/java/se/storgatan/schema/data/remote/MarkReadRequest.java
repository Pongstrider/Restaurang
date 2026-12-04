package se.storgatan.schema.data.remote;

import java.util.List;

public class MarkReadRequest {
    private final List<String> ids;

    public MarkReadRequest(List<String> ids) { this.ids = ids; }
    public List<String> getIds() { return ids; }
}
