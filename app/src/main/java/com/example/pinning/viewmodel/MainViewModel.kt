package com.example.pinning.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pinning.network.NetworkResult
import com.example.pinning.network.models.Post
import com.example.pinning.repository.PostRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(private val repository: PostRepository) : ViewModel() {

    private val _postState = MutableStateFlow<NetworkResult<Post>>(NetworkResult.Loading)
    val postState: StateFlow<NetworkResult<Post>> = _postState

    fun fetchPost() {
        viewModelScope.launch {
            _postState.value = NetworkResult.Loading
            _postState.value = repository.getPost()
        }
    }
}