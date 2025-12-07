package com.example.pinning.network

import android.util.Log
import com.example.pinning.network.api.ApiService
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {

    private const val BASE_URL = "https://jsonplaceholder.typicode.com/"

    // Variables de estado
    var usePinning = true
    var discoveredPins: List<String>? = null

    /**
     * ✅ Resetea todo el estado del módulo
     * CRÍTICO: Invalida los caches para forzar recreación
     */
    fun reset() {
        Log.d("NetworkModule", "🔄 RESET - Limpiando estado anterior")
        // NO guardamos nada en cache - siempre recreamos
    }

    private fun buildCertificatePinner(): CertificatePinner? {
        Log.d("NetworkModule", "🔨 buildCertificatePinner llamado")
        Log.d("NetworkModule", "   - usePinning: $usePinning")
        Log.d("NetworkModule", "   - discoveredPins: $discoveredPins")

        if (!usePinning) {
            Log.d("NetworkModule", "⚠️ Pinning DESACTIVADO")
            return null
        }

        val pins = discoveredPins

        return if (pins != null && pins.isNotEmpty()) {
            Log.d("NetworkModule", "✅ Construyendo pinner con ${pins.size} pins:")
            pins.forEachIndexed { index, pin ->
                Log.d("NetworkModule", "   Pin $index: $pin")
            }

            val builder = CertificatePinner.Builder()
            pins.forEach { pin ->
                Log.d("NetworkModule", "   Agregando pin: $pin")
                builder.add("jsonplaceholder.typicode.com", pin)
            }
            val pinner = builder.build()
            Log.d("NetworkModule", "✅ CertificatePinner creado con ${pins.size} pins")
            pinner
        } else {
            // Pin falso para descubrir los reales
            Log.d("NetworkModule", "🔍 Usando pin falso para descubrir")
            CertificatePinner.Builder()
                .add(
                    "jsonplaceholder.typicode.com",
                    "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
                )
                .build()
        }
    }

    fun buildOkHttpClient(): OkHttpClient {
        // ✅ SIEMPRE construimos un NUEVO cliente, sin cache
        Log.d("NetworkModule", "🔨 Construyendo NUEVO OkHttpClient")
        Log.d("NetworkModule", "   - usePinning: $usePinning")
        Log.d("NetworkModule", "   - discoveredPins: $discoveredPins")

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val builder = OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                try {
                    chain.proceed(chain.request())
                } catch (e: javax.net.ssl.SSLPeerUnverifiedException) {
                    val message = e.message ?: ""
                    Log.e("CertificatePinning", "❌ Pinning falló")
                    Log.e("CertificatePinning", "📋 Mensaje completo: $message")

                    // Extraer pins del mensaje de error
                    val regex = "sha256/([A-Za-z0-9+/=]+)".toRegex()
                    val foundPins = regex.findAll(message).map { it.value }.toList()

                    if (foundPins.isNotEmpty()) {
                        Log.d("CertificatePinning", "🔑 Pins encontrados: $foundPins")
                        foundPins.forEachIndexed { index, pin ->
                            Log.d("CertificatePinning", "   Pin $index: $pin")
                        }
                    }

                    throw e
                }
            }

        buildCertificatePinner()?.let { pinner ->
            Log.d("NetworkModule", "🔐 Aplicando CertificatePinner")
            builder.certificatePinner(pinner)
        }

        val client = builder.build()
        Log.d("NetworkModule", "✅ OkHttpClient construido (SIN cache)")
        return client
    }

    fun provideRetrofit(): Retrofit {
        // ✅ SIEMPRE construimos un NUEVO Retrofit, sin cache
        Log.d("NetworkModule", "🔨 Construyendo NUEVO Retrofit")
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(buildOkHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        Log.d("NetworkModule", "✅ Retrofit construido (SIN cache)")
        return retrofit
    }

    fun provideApiService(): ApiService {
        return provideRetrofit().create(ApiService::class.java)
    }

    fun recreateClient(): ApiService {
        Log.d("NetworkModule", "🔄 recreateClient() llamado - creando desde cero")
        return provideApiService()
    }
}