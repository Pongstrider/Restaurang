package se.storgatan.schema.domain;

public class ShiftConflictException extends AppException {
    public ShiftConflictException() {
        super("Passet gick inte att ta. Det krockar med ditt schema eller har redan tagits.");
    }
    public ShiftConflictException(String message) { super(message); }
}
