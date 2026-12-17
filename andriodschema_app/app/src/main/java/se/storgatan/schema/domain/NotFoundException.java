package se.storgatan.schema.domain;

public class NotFoundException extends AppException {
    public NotFoundException() { super("Hittade inte passet. Det kan ha ändrats."); }
    public NotFoundException(String message) { super(message); }
}
