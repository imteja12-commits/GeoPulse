package dev.geopulse.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.geopulse.app.data.crypto.AndroidKeystoreTinkCipher
import dev.geopulse.app.data.crypto.SecretCipher
import dev.geopulse.app.data.db.DeliveryLogDao
import dev.geopulse.app.data.db.DiagnosticLogDao
import dev.geopulse.app.data.db.GeoPulseDatabase
import dev.geopulse.app.data.db.LocationEventDao
import dev.geopulse.app.data.db.ScheduleDao
import dev.geopulse.app.data.location.DefaultTrackingController
import dev.geopulse.app.data.location.FusedLocationClientImpl
import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.data.network.AndroidMapSnapshotRenderer
import dev.geopulse.app.data.network.DestinationHttpApi
import dev.geopulse.app.data.network.ExponentialBackoffDelayStrategy
import dev.geopulse.app.data.network.RetryDelayStrategy
import dev.geopulse.app.data.network.SecretRedactor
import dev.geopulse.app.data.repository.DefaultDestinationRepository
import dev.geopulse.app.data.repository.DefaultDiagnosticsRepository
import dev.geopulse.app.data.repository.DefaultLocationHistoryRepository
import dev.geopulse.app.data.repository.DefaultMapSnapshotRepository
import dev.geopulse.app.data.repository.DefaultSettingsRepository
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("geopulse_preferences") },
        )

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GeoPulseDatabase =
        Room.databaseBuilder(
            context,
            GeoPulseDatabase::class.java,
            "geopulse.db",
        ).build()

    @Provides
    fun provideLocationEventDao(db: GeoPulseDatabase): LocationEventDao = db.locationEventDao()

    @Provides
    fun provideDeliveryLogDao(db: GeoPulseDatabase): DeliveryLogDao = db.deliveryLogDao()

    @Provides
    fun provideDiagnosticLogDao(db: GeoPulseDatabase): DiagnosticLogDao = db.diagnosticLogDao()

    @Provides
    fun provideScheduleDao(db: GeoPulseDatabase): ScheduleDao = db.scheduleDao()

    @Provides
    @Singleton
    fun provideFusedLocationClient(@ApplicationContext context: Context): FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val redactedLogger = HttpLoggingInterceptor { message ->
            android.util.Log.d("GeoPulseHttp", SecretRedactor.redact(message))
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(redactedLogger)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        val json = Json { ignoreUnknownKeys = true }
        return Retrofit.Builder()
            .baseUrl("https://api.telegram.org/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideDestinationHttpApi(retrofit: Retrofit): DestinationHttpApi =
        retrofit.create(DestinationHttpApi::class.java)

    @Provides
    @Singleton
    fun provideRetryDelayStrategy(): RetryDelayStrategy = ExponentialBackoffDelayStrategy()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {

    @Binds
    @Singleton
    abstract fun bindSecretCipher(impl: AndroidKeystoreTinkCipher): SecretCipher

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: DefaultSettingsRepository): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindDestinationRepository(impl: DefaultDestinationRepository): DestinationRepository

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(impl: DefaultLocationHistoryRepository): LocationHistoryRepository

    @Binds
    @Singleton
    abstract fun bindDiagnosticsRepository(impl: DefaultDiagnosticsRepository): DiagnosticsRepository

    @Binds
    @Singleton
    abstract fun bindLocationClient(impl: FusedLocationClientImpl): LocationClient

    @Binds
    @Singleton
    abstract fun bindTrackingController(impl: DefaultTrackingController): TrackingController

    @Binds
    @Singleton
    abstract fun bindCoordinateCardRenderer(impl: AndroidCoordinateCardRenderer): CoordinateCardRenderer

    @Binds
    @Singleton
    abstract fun bindMapSnapshotRepository(impl: DefaultMapSnapshotRepository): MapSnapshotRepository

    @Binds
    @Singleton
    abstract fun bindMapSnapshotRenderer(impl: AndroidMapSnapshotRenderer): MapSnapshotRenderer
}
