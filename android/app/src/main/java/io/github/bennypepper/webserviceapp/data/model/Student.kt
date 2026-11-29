package io.github.bennypepper.webserviceapp.data.model

data class Student(
    val id: Long,
    val nim: String,
    val name: String,
    val major: String,
    val address: String,
    val photoUrl: String = ""
)

enum class AppMode {
    DEMO,
    SERVER
}

sealed class AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>()
    data class Error(
        val message: String,
        val isUnauthorized: Boolean = false,
        val isDuplicateNim: Boolean = false,
        val isNotFound: Boolean = false
    ) : AppResult<Nothing>()
}
