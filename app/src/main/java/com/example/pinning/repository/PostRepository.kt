package com.example.pinning.repository
import com.example.pinning.network.NetworkResult
import com.example.pinning.network.api.ApiService
import com.example.pinning.network.models.Post

class PostRepository(private val apiService: ApiService) {

    suspend fun getPost(): NetworkResult<Post> {
        return try {
            val response = apiService.getPost()
            if (response.isSuccessful && response.body() != null) {
                NetworkResult.Success(response.body()!!)
            } else {
                NetworkResult.Error("Error: ${response.code()} - ${response.message()}")
            }
        } catch (e: javax.net.ssl.SSLPeerUnverifiedException) {
            // Este error ocurre cuando el pin no coincide
            NetworkResult.Error("⚠️ Certificate Pinning falló: El certificado del servidor no coincide con los pins configurados")
        } catch (e: Exception) {
            NetworkResult.Error("Error de conexión: ${e.localizedMessage}")
        }
    }
}