package io.github.bennypepper.webserviceapp.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.data.model.StudentFilter
import io.github.bennypepper.webserviceapp.data.repository.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val allStudents: List<Student> = emptyList(),
    val filteredStudents: List<Student> = emptyList(),
    val availableMajors: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedMajor: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false
) {
    val hasActiveFilter: Boolean
        get() = searchQuery.isNotBlank() || !selectedMajor.isNullOrBlank()
}

class MainViewModel(
    private val repository: StudentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun loadStudents() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getStudents()) {
                is AppResult.Success -> {
                    _uiState.update { current ->
                        val majors = StudentFilter.extractMajors(result.data)
                        val keepMajor = current.selectedMajor?.takeIf { selected ->
                            majors.any { it.equals(selected, ignoreCase = true) }
                        }
                        val filtered = StudentFilter.filter(result.data, current.searchQuery, keepMajor)
                        current.copy(
                            allStudents = result.data,
                            filteredStudents = filtered,
                            availableMajors = majors,
                            selectedMajor = keepMajor,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            errorMessage = result.message,
                            sessionExpired = result.isUnauthorized
                        )
                    }
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            val filtered = StudentFilter.filter(current.allStudents, query, current.selectedMajor)
            current.copy(searchQuery = query, filteredStudents = filtered)
        }
    }

    fun selectMajor(major: String?) {
        _uiState.update { current ->
            val filtered = StudentFilter.filter(current.allStudents, current.searchQuery, major)
            current.copy(selectedMajor = major, filteredStudents = filtered)
        }
    }

    fun clearFilters() {
        _uiState.update { current ->
            current.copy(
                searchQuery = "",
                selectedMajor = null,
                filteredStudents = current.allStudents
            )
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onComplete()
        }
    }

    class Factory(private val repository: StudentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
