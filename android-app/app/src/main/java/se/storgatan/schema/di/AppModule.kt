package se.storgatan.schema.di

import android.content.Context
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import se.storgatan.schema.BuildConfig
import se.storgatan.schema.data.fake.FakeRepository
import se.storgatan.schema.data.remote.AuthInterceptor
import se.storgatan.schema.data.remote.RemoteAuthRepository
import se.storgatan.schema.data.remote.RemoteShiftRepository
import se.storgatan.schema.data.remote.SchemaApi
import se.storgatan.schema.data.session.DataStoreSessionStore
import se.storgatan.schema.data.session.SessionStore
import se.storgatan.schema.domain.AuthRepository
import se.storgatan.schema.domain.ShiftRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideSessionStore(
        @ApplicationContext context: Context,
        scope: CoroutineScope,
    ): SessionStore = DataStoreSessionStore(context, scope)

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(session: SessionStore): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(session))
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            })
            .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideSchemaApi(retrofit: Retrofit): SchemaApi =
        retrofit.create(SchemaApi::class.java)

    @Provides
    @Singleton
    fun provideAuthRepository(api: SchemaApi, session: SessionStore): AuthRepository {
        if (BuildConfig.USE_FAKE_BACKEND) {
            return FakeRepository(session)
        }
        return RemoteAuthRepository(api, session)
    }

    @Provides
    @Singleton
    fun provideShiftRepository(api: SchemaApi, session: SessionStore): ShiftRepository {
        if (BuildConfig.USE_FAKE_BACKEND) {
            return FakeRepository(session)
        }
        return RemoteShiftRepository(api, session)
    }
}
