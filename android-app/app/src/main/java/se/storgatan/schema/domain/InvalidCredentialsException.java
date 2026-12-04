package se.storgatan.schema.domain;

public class InvalidCredentialsException extends AppException {
    public InvalidCredentialsException() { super("Fel e-post eller lösenord."); }
}
