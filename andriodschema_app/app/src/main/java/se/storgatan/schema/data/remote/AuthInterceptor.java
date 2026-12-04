package se.storgatan.schema.data.remote;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import se.storgatan.schema.data.session.SessionStore;

public class AuthInterceptor implements Interceptor {
    private final SessionStore session;

    public AuthInterceptor(SessionStore session) { this.session = session; }

    @Override
    public Response intercept(Chain chain) throws IOException {
        String token = session.getToken();
        Request request = token != null
                ? chain.request().newBuilder().header("Authorization", "Bearer " + token).build()
                : chain.request();
        return chain.proceed(request);
    }
}
