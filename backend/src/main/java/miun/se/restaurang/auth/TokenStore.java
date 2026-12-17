package miun.se.restaurang.auth;

import jakarta.inject.Singleton;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class TokenStore {

    private final ConcurrentHashMap<String, String> tokens = new ConcurrentHashMap<>();

    public String createToken(String employeeId) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, employeeId);
        return token;
    }

    public String getEmployeeId(String token) {
        return tokens.get(token);
    }

    public void removeToken(String token) {
        tokens.remove(token);
    }

    public void removeTokensForEmployee(String employeeId) {
        tokens.entrySet().removeIf(entry -> employeeId.equals(entry.getValue()));
    }
}
