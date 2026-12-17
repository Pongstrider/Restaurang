package se.storgatan.schema.data.remote;

import java.io.IOException;

import retrofit2.HttpException;
import retrofit2.Response;
import se.storgatan.schema.data.session.SessionStore;
import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.AuthRepository;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.InvalidCredentialsException;

public class RemoteAuthRepository implements AuthRepository {
    private final SchemaApi api;
    private final SessionStore session;

    public RemoteAuthRepository(SchemaApi api, SessionStore session) {
        this.api = api;
        this.session = session;
    }

    @Override
    public Employee login(String email, String password) throws AppException {
        try {
            Response<LoginResponse> response = api.login(new LoginRequest(email.trim(), password)).execute();
            if (!response.isSuccessful()) throw ApiCallHelper.mapError(response.code());
            LoginResponse body = response.body();
            if (body == null || body.getEmployee() == null) {
                throw new InvalidCredentialsException();
            }
            if ("ADMIN".equalsIgnoreCase(body.getEmployee().getRole())) {
                throw new InvalidCredentialsException();
            }
            Employee employee = body.getEmployee().toDomain();
            session.save(body.getToken(), employee);
            return employee;
        } catch (AppException e) {
            throw e;
        } catch (IOException e) {
            throw new se.storgatan.schema.domain.NetworkException();
        }
    }

    @Override
    public void logout() {
        session.clear();
    }
}
