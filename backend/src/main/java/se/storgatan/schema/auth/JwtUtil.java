package se.storgatan.schema.auth;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class JwtUtil {

    private static final String SECRET = "schemaappen-secret-change-in-production";
    private static final long EXPIRY_MS = 24 * 60 * 60 * 1000;

    public static String generateToken(Long employeeId) {
        String header = base64("""
                {"alg":"HS256","typ":"JWT"}""");
        long now = System.currentTimeMillis() / 1000;
        String payload = base64("""
                {"sub":"%d","iat":%d,"exp":%d}""".formatted(employeeId, now, now + EXPIRY_MS / 1000));
        String signature = sign(header + "." + payload);
        return header + "." + payload + "." + signature;
    }

    public static Long validateToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;

            String expectedSig = sign(parts[0] + "." + parts[1]);
            if (!expectedSig.equals(parts[2])) return null;

            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);

            String sub = extractField(payload, "sub");
            long exp = Long.parseLong(extractField(payload, "exp"));

            if (System.currentTimeMillis() / 1000 > exp) return null;

            return Long.parseLong(sub);
        } catch (Exception e) {
            return null;
        }
    }

    private static String base64(String input) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(input.getBytes(StandardCharsets.UTF_8));
    }

    private static String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String extractField(String json, String field) {
        String key = "\"" + field + "\":";
        int start = json.indexOf(key) + key.length();
        if (json.charAt(start) == '"') {
            start++;
            int end = json.indexOf('"', start);
            return json.substring(start, end);
        }
        int end = start;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') end++;
        return json.substring(start, end);
    }
}
