package com.example.demo1.api;

import com.example.demo1.model.Meny;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.GET;

public interface ApiService
{
    @GET("meny")
    Call<List<Meny>> getMeny();
}
