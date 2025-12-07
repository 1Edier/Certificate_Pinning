package com.example.pinning.network.api

import com.example.pinning.network.models.Post
import retrofit2.Response
import retrofit2.http.GET

interface ApiService {
    @GET("posts/1")
    suspend fun getPost(): Response<Post>
}