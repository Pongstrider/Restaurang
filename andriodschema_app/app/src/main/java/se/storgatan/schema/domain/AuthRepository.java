package se.storgatan.schema.domain;

public interface AuthRepository {
    Employee login(String email, String password) throws AppException;
    void logout();
}
