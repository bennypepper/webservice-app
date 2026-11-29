package io.github.bennypepper.webserviceapp.ui.form

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.model.StudentValidationResult
import io.github.bennypepper.webserviceapp.data.model.StudentValidator
import io.github.bennypepper.webserviceapp.data.repository.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FormSuccessType {
    ADDED,
    UPDATED,
    DELETED
}

data class StudentFormUiState(
    val isSubmitting: Boolean = false,
    val validation: StudentValidationResult = StudentValidationResult(),
    val errorMessage: String? = null,
    val isDuplicateNim: Boolean = false,
    val sessionExpired: Boolean = false,
    val successType: FormSuccessType? = null
)

class StudentFormViewModel(
    private val repository: StudentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentFormUiState())
    val uiState: StateFlow<StudentFormUiState> = _uiState.asStateFlow()

    fun saveStudent(
        editingId: Long?,
        nim: String,
        name: String,
        major: String,
        address: String,
        pickedPhotoUri: Uri?,
        removeExistingPhoto: Boolean
    ) {
        val validation = StudentValidator.validate(nim, name, major, address)
        if (!validation.isValid) {
            _uiState.update { it.copy(validation = validation, errorMessage = null, isDuplicateNim = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    validation = StudentValidationResult(),
                    errorMessage = null,
                    isDuplicateNim = false
                )
            }

            val result = if (editingId == null) {
                repository.createStudent(nim, name, major, address, pickedPhotoUri)
            } else {
                repository.updateStudent(editingId, nim, name, major, address, pickedPhotoUri, removeExistingPhoto)
            }

            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            successType = if (editingId == null) FormSuccessType.ADDED else FormSuccessType.UPDATED
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = result.message,
                            isDuplicateNim = result.isDuplicateNim,
                            sessionExpired = result.isUnauthorized
                        )
                    }
                }
            }
        }
    }

    fun deleteStudent(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val result = repository.deleteStudent(id)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(isSubmitting = false, successType = FormSuccessType.DELETED)
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = result.message,
                            sessionExpired = result.isUnauthorized
                        )
                    }
                }
            }
        }
    }

    fun clearTransientError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(private val repository: StudentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudentFormViewModel(repository) as T
        }
    }
}
