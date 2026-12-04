package com.example.demo1.data;

import java.io.IOException;

public class HttpStatusException extends IOException {
    private final int statusCode;
    private final String serverMessage;
    private final String serverCode;

    public HttpStatusException(int statusCode, String serverMessage, String serverCode) {
        super("HTTP " + statusCode);
        this.statusCode = statusCode;
        this.serverMessage = serverMessage;
        this.serverCode = serverCode;
    }

    public int getStatusCode() { return statusCode; }
    public String getServerMessage() { return serverMessage; }
    public String getServerCode() { return serverCode; }
}
