package se.storgatan.schema.domain;

public final class ErrorUtils {
    private ErrorUtils() {}

    public static String userMessage(Throwable t) {
        if (t instanceof AppException) return t.getMessage();
        return "Något gick fel. Försök igen.";
    }
}
