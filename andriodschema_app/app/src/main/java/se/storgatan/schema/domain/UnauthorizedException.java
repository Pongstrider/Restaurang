package se.storgatan.schema.domain;

public class UnauthorizedException extends AppException {
    public UnauthorizedException() { super("Du har loggats ut. Logga in igen."); }
}
