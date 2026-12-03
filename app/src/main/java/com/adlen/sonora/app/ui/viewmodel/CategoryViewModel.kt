package com.adlen.sonora.app.ui.viewmodel

import com.adlen.sonora.app.di.Graph
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adlen.sonora.app.data.api.Response
import com.adlen.sonora.app.data.entity.LibraryEntry
import com.adlen.sonora.app.ui.repository.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CategoryViewModel constructor(private val repository: AppRepository = Graph.repository) : ViewModel() {

    private val _playlists: MutableStateFlow<Response<List<LibraryEntry>>> = MutableStateFlow(Response.Loading())
    val playlists: StateFlow<Response<List<LibraryEntry>>> = _playlists

    private var genreKey: String? = null
    private var job: kotlinx.coroutines.Job? = null

    fun load(genre: String, force: Boolean = false) {
        if (!force && genreKey == genre) return
        genreKey = genre
        job?.cancel()
        _playlists.value = Response.Loading()
        job = viewModelScope.launch(Dispatchers.IO) {
            repository.provideCategoryPlaylists(genre).collect { _playlists.value = it }
        }
    }

    /** Try again on the same genre: the key no longer blocks a reload. */
    fun reload(genre: String) = load(genre, force = true)
}
