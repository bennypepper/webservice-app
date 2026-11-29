package io.github.bennypepper.webserviceapp.data.repository

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import io.github.bennypepper.webserviceapp.data.local.DemoSeedData
import io.github.bennypepper.webserviceapp.data.local.SessionPreferences
import io.github.bennypepper.webserviceapp.data.local.StudentDao
import io.github.bennypepper.webserviceapp.data.local.StudentEntity
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.data.remote.ActionResponseDto
import io.github.bennypepper.webserviceapp.data.remote.PhotoFileHelper
import io.github.bennypepper.webserviceapp.data.remote.RetrofitClientFactory
import io.github.bennypepper.webserviceapp.data.remote.StudentApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File

interface StudentRepository {
    suspend fun getStudents(): AppResult<List<Student>>
    suspend fun createStudent(
        nim: String,
        name: String,
        major: String,
        address: String,
        photoUri: Uri?
    ): AppResult<Student>

    suspend fun updateStudent(
        id: Long,
        nim: String,
        name: String,
        major: String,
        address: String,
        newPhotoUri: Uri?,
        removePhoto: Boolean
    ): AppResult<Student>

    suspend fun deleteStudent(id: Long): AppResult<Unit>
    suspend fun login(username: String, password: String): AppResult<String>
    suspend fun logout()
}

class OfflineDemoStudentRepository(
    private val context: Context,
    private val dao: StudentDao,
    private val prefs: SessionPreferences
) : StudentRepository {

    private suspend fun ensureSeeded() {
        if (!prefs.isDemoSeeded) {
            if (dao.count() == 0) {
                dao.insertAll(DemoSeedData.initialStudents)
            }
            prefs.isDemoSeeded = true
        }
    }

    override suspend fun getStudents(): AppResult<List<Student>> = withContext(Dispatchers.IO) {
        ensureSeeded()
        AppResult.Success(dao.getAll().map { it.toModel() })
    }

    override suspend fun createStudent(
        nim: String,
        name: String,
        major: String,
        address: String,
        photoUri: Uri?
    ): AppResult<Student> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val cleanNim = nim.trim()
        if (dao.getByNim(cleanNim) != null) {
            return@withContext AppResult.Error("NIM already registered.", isDuplicateNim = true)
        }

        val savedPhotoPath = if (photoUri != null) {
            val file = PhotoFileHelper.copyPickedPhotoToPrivateFile(context, photoUri, persistent = true)
                ?: return@withContext AppResult.Error("Could not read selected photo.")
            Uri.fromFile(file).toString()
        } else {
            ""
        }

        val entity = StudentEntity(
            nim = cleanNim,
            name = name.trim(),
            major = major.trim(),
            address = address.trim(),
            photoPath = savedPhotoPath
        )
        val newId = dao.insert(entity)
        AppResult.Success(entity.copy(id = newId).toModel())
    }

    override suspend fun updateStudent(
        id: Long,
        nim: String,
        name: String,
        major: String,
        address: String,
        newPhotoUri: Uri?,
        removePhoto: Boolean
    ): AppResult<Student> = withContext(Dispatchers.IO) {
        val existing = dao.getById(id)
            ?: return@withContext AppResult.Error("Student record not found.", isNotFound = true)

        val cleanNim = nim.trim()
        val conflict = dao.getByNim(cleanNim)
        if (conflict != null && conflict.id != id) {
            return@withContext AppResult.Error("NIM already registered.", isDuplicateNim = true)
        }

        var nextPhotoPath = existing.photoPath
        if (newPhotoUri != null) {
            val file = PhotoFileHelper.copyPickedPhotoToPrivateFile(context, newPhotoUri, persistent = true)
                ?: return@withContext AppResult.Error("Could not read selected photo.")
            PhotoFileHelper.deleteLocalPhotoIfManaged(context, existing.photoPath)
            nextPhotoPath = Uri.fromFile(file).toString()
        } else if (removePhoto) {
            PhotoFileHelper.deleteLocalPhotoIfManaged(context, existing.photoPath)
            nextPhotoPath = ""
        }

        val updated = existing.copy(
            nim = cleanNim,
            name = name.trim(),
            major = major.trim(),
            address = address.trim(),
            photoPath = nextPhotoPath
        )
        dao.update(updated)
        AppResult.Success(updated.toModel())
    }

    override suspend fun deleteStudent(id: Long): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getById(id)
            ?: return@withContext AppResult.Error("Student record not found.", isNotFound = true)
        dao.deleteById(id)
        PhotoFileHelper.deleteLocalPhotoIfManaged(context, existing.photoPath)
        AppResult.Success(Unit)
    }

    override suspend fun login(username: String, password: String): AppResult<String> {
        prefs.startDemoSession()
        return AppResult.Success("demo")
    }

    override suspend fun logout() {
        prefs.clearSession()
    }
}

class RemoteStudentRepository(
    private val context: Context?,
    private val prefs: SessionPreferences?,
    private val apiProvider: () -> StudentApiService,
    private val baseUrlProvider: () -> String,
    private val photoPreparer: (Uri) -> File? = { uri ->
        context?.let { PhotoFileHelper.copyPickedPhotoToPrivateFile(it, uri, persistent = false) }
    }
) : StudentRepository {

    private val gson = Gson()
    private val textMediaType = "text/plain".toMediaType()

    override suspend fun login(username: String, password: String): AppResult<String> = withContext(Dispatchers.IO) {
        try {
            val response = apiProvider().login(username.trim(), password)
            if (response.isSuccessful) {
                val body = response.body()
                val token = body?.token.orEmpty()
                if (body != null && body.isSuccess() && token.isNotEmpty()) {
                    val loggedUser = body.user?.username ?: username.trim()
                    prefs?.saveServerSession(token, loggedUser)
                    return@withContext AppResult.Success(token)
                }
                return@withContext AppResult.Error(body?.message ?: "Invalid credentials.")
            }
            parseErrorResponse(response)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Unable to reach server.")
        }
    }

    override suspend fun logout() = withContext(Dispatchers.IO) {
        try {
            if (prefs?.authToken?.isNotEmpty() == true) {
                apiProvider().logout()
            }
        } catch (_: Exception) {
            // Clear local session even if server is unreachable.
        } finally {
            prefs?.clearSession()
        }
    }

    override suspend fun getStudents(): AppResult<List<Student>> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = baseUrlProvider()
            val response = apiProvider().getStudents()
            if (response.isSuccessful) {
                val list = response.body().orEmpty().map { it.toModel(baseUrl) }
                return@withContext AppResult.Success(list)
            }
            parseErrorResponse(response)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Unable to reach server.")
        }
    }

    override suspend fun createStudent(
        nim: String,
        name: String,
        major: String,
        address: String,
        photoUri: Uri?
    ): AppResult<Student> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            val photoPart = if (photoUri != null) {
                tempFile = photoPreparer(photoUri)
                    ?: return@withContext AppResult.Error("Could not read selected photo.")
                PhotoFileHelper.toMultipartPart(tempFile)
            } else {
                null
            }

            val response = apiProvider().insertStudent(
                nim = nim.trim().toRequestBody(textMediaType),
                name = name.trim().toRequestBody(textMediaType),
                major = major.trim().toRequestBody(textMediaType),
                address = address.trim().toRequestBody(textMediaType),
                photo = photoPart
            )
            handleMutationResponse(response, fallback = Student(0L, nim.trim(), name.trim(), major.trim(), address.trim()))
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Unable to reach server.")
        } finally {
            tempFile?.delete()
        }
    }

    override suspend fun updateStudent(
        id: Long,
        nim: String,
        name: String,
        major: String,
        address: String,
        newPhotoUri: Uri?,
        removePhoto: Boolean
    ): AppResult<Student> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            val photoPart = if (newPhotoUri != null) {
                tempFile = photoPreparer(newPhotoUri)
                    ?: return@withContext AppResult.Error("Could not read selected photo.")
                PhotoFileHelper.toMultipartPart(tempFile)
            } else {
                null
            }

            val response = apiProvider().updateStudent(
                id = id.toString().toRequestBody(textMediaType),
                nim = nim.trim().toRequestBody(textMediaType),
                name = name.trim().toRequestBody(textMediaType),
                major = major.trim().toRequestBody(textMediaType),
                address = address.trim().toRequestBody(textMediaType),
                removePhoto = (if (removePhoto) "1" else "0").toRequestBody(textMediaType),
                photo = photoPart
            )
            handleMutationResponse(response, fallback = Student(id, nim.trim(), name.trim(), major.trim(), address.trim()))
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Unable to reach server.")
        } finally {
            tempFile?.delete()
        }
    }

    override suspend fun deleteStudent(id: Long): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiProvider().deleteStudent(id.toString())
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null || body.isSuccess()) {
                    return@withContext AppResult.Success(Unit)
                }
                return@withContext AppResult.Error(body.message ?: "Delete failed.")
            }
            parseErrorResponse(response)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Unable to reach server.")
        }
    }

    private fun handleMutationResponse(
        response: Response<ActionResponseDto>,
        fallback: Student
    ): AppResult<Student> {
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null && body.isSuccess()) {
                val baseUrl = baseUrlProvider()
                val mapped = body.data?.toModel(baseUrl) ?: fallback
                return AppResult.Success(mapped)
            }
            return AppResult.Error(body?.message ?: "Request failed.")
        }
        return parseErrorResponse(response)
    }

    private fun parseErrorResponse(response: Response<*>): AppResult.Error {
        val raw = try {
            response.errorBody()?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val parsedMsg = try {
            gson.fromJson(raw, ActionResponseDto::class.java)?.message
        } catch (_: Exception) {
            null
        }
        val message = parsedMsg?.takeIf { it.isNotBlank() } ?: "Server error (HTTP ${response.code()})"
        return AppResult.Error(
            message = message,
            isUnauthorized = response.code() == 401,
            isDuplicateNim = response.code() == 409,
            isNotFound = response.code() == 404
        )
    }
}

class RepositoryRouter(
    private val prefs: SessionPreferences,
    private val demoRepository: OfflineDemoStudentRepository,
    private val remoteRepository: RemoteStudentRepository
) : StudentRepository {

    private fun active(): StudentRepository =
        if (prefs.appMode == AppMode.SERVER) remoteRepository else demoRepository

    override suspend fun getStudents(): AppResult<List<Student>> = active().getStudents()

    override suspend fun createStudent(
        nim: String,
        name: String,
        major: String,
        address: String,
        photoUri: Uri?
    ): AppResult<Student> = active().createStudent(nim, name, major, address, photoUri)

    override suspend fun updateStudent(
        id: Long,
        nim: String,
        name: String,
        major: String,
        address: String,
        newPhotoUri: Uri?,
        removePhoto: Boolean
    ): AppResult<Student> = active().updateStudent(id, nim, name, major, address, newPhotoUri, removePhoto)

    override suspend fun deleteStudent(id: Long): AppResult<Unit> = active().deleteStudent(id)

    override suspend fun login(username: String, password: String): AppResult<String> =
        remoteRepository.login(username, password)

    override suspend fun logout() = active().logout()

    fun enterDemoMode() {
        prefs.startDemoSession()
    }

    companion object {
        fun create(context: Context, prefs: SessionPreferences, dao: StudentDao): RepositoryRouter {
            val demo = OfflineDemoStudentRepository(context, dao, prefs)
            val remote = RemoteStudentRepository(
                context = context,
                prefs = prefs,
                apiProvider = { RetrofitClientFactory.create(prefs.serverUrl) { prefs.authToken } },
                baseUrlProvider = { prefs.serverUrl }
            )
            return RepositoryRouter(prefs, demo, remote)
        }
    }
}
