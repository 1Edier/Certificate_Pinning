package com.example.pinning.utils

import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

object CertificatePinHelper {

    /**
     * Función para descubrir los pins de un dominio
     * Ejecutar esta función SIN pins configurados para ver los pins reales
     */
    fun discoverPins(hostname: String) {
        val client = OkHttpClient.Builder()
            .certificatePinner(
                CertificatePinner.Builder()
                    .add(hostname, "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
                    .build()
            )
            .build()

        val request = okhttp3.Request.Builder()
            .url("https://$hostname")
            .build()

        try {
            client.newCall(request).execute()
        } catch (e: javax.net.ssl.SSLPeerUnverifiedException) {
            // El mensaje de error contendrá los pins reales
            println("Pins descubiertos para $hostname:")
            println(e.message)
        }
    }
}
