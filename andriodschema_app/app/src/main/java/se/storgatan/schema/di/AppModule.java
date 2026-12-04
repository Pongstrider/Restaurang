package se.storgatan.schema.di;

import android.content.Context;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import se.storgatan.schema.BuildConfig;
import se.storgatan.schema.data.fake.FakeRepository;
import se.storgatan.schema.data.remote.AuthInterceptor;
import se.storgatan.schema.data.remote.RemoteAuthRepository;
import se.storgatan.schema.data.remote.RemoteShiftRepository;
import se.storgatan.schema.data.remote.SchemaApi;
import se.storgatan.schema.data.session.SessionStore;
import se.storgatan.schema.data.session.SharedPrefsSessionStore;
import se.storgatan.schema.domain.AuthRepository;
import se.storgatan.schema.domain.ShiftRepository;

@Module
@InstallIn(SingletonComponent.class)
public final class AppModule {

    @Provides
    @Singleton
    static SessionStore provideSessionStore(@ApplicationContext Context context) {
        return new SharedPrefsSessionStore(context);
    }

    @Provides
    @Singleton
    static OkHttpClient provideOkHttpClient(SessionStore session) {
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(HttpLoggingInterceptor.Level.BODY);
        return new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(session))
                .addInterceptor(logging)
                .build();
    }

    @Provides
    @Singleton
    static Retrofit provideRetrofit(OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    @Provides
    @Singleton
    static SchemaApi provideSchemaApi(Retrofit retrofit) {
        return retrofit.create(SchemaApi.class);
    }

    @Provides
    @Singleton
    static AuthRepository provideAuthRepository(SchemaApi api, SessionStore session) {
        if (BuildConfig.USE_FAKE_BACKEND) {
            return new FakeRepository(session);
        }
        return new RemoteAuthRepository(api, session);
    }

    @Provides
    @Singleton
    static ShiftRepository provideShiftRepository(SchemaApi api, SessionStore session) {
        if (BuildConfig.USE_FAKE_BACKEND) {
            return new FakeRepository(session);
        }
        return new RemoteShiftRepository(api, session);
    }
}
