package io.github.bennypepper.webserviceapp.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface StudentApiService {

    @FormUrlEncoded
    @POST("login.php")
    suspend fun login(
        @Field("username") username: String,
        @Field("password") password: String
    ): Response<LoginResponseDto>

    @POST("logout.php")
    suspend fun logout(): Response<ActionResponseDto>

    @GET("mahasiswa.php")
    suspend fun getStudents(
        @Query("cari") query: String? = null
    ): Response<List<StudentDto>>

    @Multipart
    @POST("insert.php")
    suspend fun insertStudent(
        @Part("NIM") nim: RequestBody,
        @Part("Nama") name: RequestBody,
        @Part("Jurusan") major: RequestBody,
        @Part("Alamat") address: RequestBody,
        @Part photo: MultipartBody.Part?
    ): Response<ActionResponseDto>

    @Multipart
    @POST("update.php")
    suspend fun updateStudent(
        @Part("id") id: RequestBody,
        @Part("NIM") nim: RequestBody,
        @Part("Nama") name: RequestBody,
        @Part("Jurusan") major: RequestBody,
        @Part("Alamat") address: RequestBody,
        @Part("remove_foto") removePhoto: RequestBody,
        @Part photo: MultipartBody.Part?
    ): Response<ActionResponseDto>

    @FormUrlEncoded
    @POST("delete.php")
    suspend fun deleteStudent(
        @Field("id") id: String
    ): Response<ActionResponseDto>
}
