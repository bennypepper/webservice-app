package io.github.bennypepper.webserviceapp.data.remote

import com.google.gson.annotations.SerializedName
import io.github.bennypepper.webserviceapp.data.model.ServerUrlValidator
import io.github.bennypepper.webserviceapp.data.model.Student

data class StudentDto(
    @SerializedName("id")
    val id: String? = null,
    @SerializedName("NIM")
    val nim: String? = null,
    @SerializedName("Nama")
    val name: String? = null,
    @SerializedName("Jurusan")
    val major: String? = null,
    @SerializedName("Alamat")
    val address: String? = null,
    @SerializedName("foto")
    val photo: String? = null
) {
    fun toModel(baseUrl: String): Student = Student(
        id = id?.toLongOrNull() ?: 0L,
        nim = nim.orEmpty(),
        name = name.orEmpty(),
        major = major.orEmpty(),
        address = address.orEmpty(),
        photoUrl = ServerUrlValidator.resolvePhotoUrl(baseUrl, photo.orEmpty())
    )
}

data class LoginUserDto(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("username")
    val username: String? = null
)

data class LoginResponseDto(
    @SerializedName("status")
    val status: String? = null,
    @SerializedName("pesan")
    val message: String? = null,
    @SerializedName("token")
    val token: String? = null,
    @SerializedName("user")
    val user: LoginUserDto? = null
) {
    fun isSuccess(): Boolean = status.equals("sukses", ignoreCase = true) ||
        status.equals("success", ignoreCase = true)
}

data class ActionResponseDto(
    @SerializedName("status")
    val status: String? = null,
    @SerializedName("pesan")
    val message: String? = null,
    @SerializedName("data")
    val data: StudentDto? = null
) {
    fun isSuccess(): Boolean = status.equals("sukses", ignoreCase = true) ||
        status.equals("success", ignoreCase = true) ||
        status.equals("berhasil", ignoreCase = true)
}
