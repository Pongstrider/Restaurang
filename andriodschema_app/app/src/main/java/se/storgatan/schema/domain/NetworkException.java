package se.storgatan.schema.domain;

public class NetworkException extends AppException {
    public NetworkException() { super("Kunde inte nå servern. Kontrollera uppkopplingen och försök igen."); }
}
