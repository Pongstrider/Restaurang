package se.storgatan.schema.domain;

public class ServerException extends AppException {
    public ServerException(int code) { super("Något gick fel på servern (" + code + "). Försök igen om en stund."); }
}
