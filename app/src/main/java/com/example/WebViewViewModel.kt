package com.example

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WebViewError(
  val failedUrl: String,
  val description: String,
  val isOffline: Boolean,
)

data class WebViewUiState(
  val homeUrl: String = DEFAULT_URL,
  val currentUrl: String = DEFAULT_URL,
  val pageTitle: String = "",
  val progress: Int = 0,
  val isLoading: Boolean = true,
  val hasCompletedInitialLoad: Boolean = false,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val error: WebViewError? = null,
) {
  companion object {
    const val DEFAULT_URL = "https://couchloop.co.uk"
  }
}

class WebViewViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(WebViewUiState())
  val uiState: StateFlow<WebViewUiState> = _uiState.asStateFlow()

  fun onPageStarted(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        isLoading = true,
        progress = 0,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        error = null,
      )
    }
  }

  fun onFirstVisualCommit() {
    _uiState.update { state ->
      if (state.error == null) {
        state.copy(hasCompletedInitialLoad = true)
      } else {
        state
      }
    }
  }

  fun onPageFinished(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        isLoading = false,
        progress = 100,
        hasCompletedInitialLoad = state.hasCompletedInitialLoad || state.error == null,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
  }

  fun onProgressChanged(newProgress: Int) {
    _uiState.update { state ->
      state.copy(
        progress = newProgress.coerceIn(0, 100),
        isLoading = newProgress in 0..99,
      )
    }
  }

  fun onReceivedTitle(title: String?) {
    if (!title.isNullOrBlank()) {
      _uiState.update { it.copy(pageTitle = title) }
    }
  }

  fun onMainFrameError(failedUrl: String, description: String, isOffline: Boolean) {
    _uiState.update { state ->
      state.copy(
        isLoading = false,
        progress = 100,
        error = WebViewError(failedUrl = failedUrl, description = description, isOffline = isOffline),
      )
    }
  }

  fun clearError() {
    _uiState.update { it.copy(error = null, isLoading = true, progress = 0) }
  }
}
