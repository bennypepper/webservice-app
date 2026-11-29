package io.github.bennypepper.webserviceapp.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.repository.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val mode: AppMode = AppMode.DEMO,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loginSucceeded: Boolean = false
)

class LoginViewModel(
    private val repository: StudentRepository,
    initialMode: AppMode = AppMode.DEMO
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState(mode = initialMode))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun setMode(mode: AppMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun signInToServer(username: String, password: String) {
        if (username.trim().isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "EMPTY_CREDENTIALS") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.login(username, password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, loginSucceeded = true) }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val repository: StudentRepository,
        private val initialMode: AppMode
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LoginViewModel(repository, initialMode) as T
        }
    }
}
