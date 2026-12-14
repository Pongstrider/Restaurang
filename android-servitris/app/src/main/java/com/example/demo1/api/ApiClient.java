package com.example.demo1.api;

import android.content.Context;

import com.example.demo1.data.BackendAddress;
import com.example.demo1.data.PayaraHttpClient;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
    private static Retrofit retrofit;
    private static String baseUrl;

    public static synchronized ApiService getApi(Context context) {
        String address = new PayaraHttpClient(BackendAddress.get(context)).getBaseUrl();
        if (retrofit == null || !address.equals(baseUrl)) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(address)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            baseUrl = address;
        }
        return retrofit.create(ApiService.class);
    }
}
