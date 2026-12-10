package com.example.demo1.data;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class PayaraHttpClient {
    private final URI baseUri;

    public PayaraHttpClient(String baseUrl) {
        String trimmed = baseUrl.trim();
        URI uri = URI.create(trimmed);
        if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null || uri.getRawFragment() != null
                || uri.getPort() == 0 || uri.getPort() > 65535) {
            throw new IllegalArgumentException("Ange en fullständig serveradress med http eller https.");
        }
        String baseStr = uri.toString();
        if (baseStr.endsWith("/")) {
            this.baseUri = URI.create(baseStr);
        } else {
            this.baseUri = URI.create(baseStr + "/");
        }
    }

    public String getBaseUrl() {
        return baseUri.toString();
    }

    public String get(String path) throws Exception {
        return request("GET", path, null);
    }

    public String post(String path, String json) throws Exception {
        return request("POST", path, json);
    }

    private String request(String method, String path, String json) throws Exception {
        URI relativePath = URI.create(path);
        if (relativePath.isAbsolute() || relativePath.getPath() == null || relativePath.getPath().startsWith("/")) {
            throw new IllegalArgumentException("Ange en relativ API-sökväg, till exempel tables.");
        }

        URL url = baseUri.resolve(relativePath).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");

            if (json != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = connection.getOutputStream()) {
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                }
            }

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                String body = readStream(connection.getErrorStream());
                String message = null;
                String code = null;
                if (body != null && !body.isEmpty()) {
                    try {
                        JSONObject details = new JSONObject(body);
                        message = details.optString("message", null);
                        code = details.optString("code", null);
                    } catch (Exception ignored) {}
                }
                throw new HttpStatusException(status, message, code);
            }

            if (status == HttpURLConnection.HTTP_NO_CONTENT) {
                return "";
            }

            return readStream(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private String readStream(InputStream stream) throws Exception {
        if (stream == null) return null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString().trim();
        }
    }
}
