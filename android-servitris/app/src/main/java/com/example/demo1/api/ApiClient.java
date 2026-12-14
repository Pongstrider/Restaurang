package com.example.demo1.api;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient
{
    private static Retrofit retrofit;
    private static String configuredBaseUrl;

    public static synchronized ApiService getApi(String baseUrl) {
        if (retrofit == null || !baseUrl.equals(configuredBaseUrl)) {
            configuredBaseUrl = baseUrl;
            retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(ApiService.class);
    }
}