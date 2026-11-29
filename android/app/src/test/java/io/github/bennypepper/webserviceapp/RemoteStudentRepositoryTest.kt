package io.github.bennypepper.webserviceapp

import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.remote.RetrofitClientFactory
import io.github.bennypepper.webserviceapp.data.repository.RemoteStudentRepository
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteStudentRepositoryTest {

    private lateinit var server: MockWebServer
    private var currentToken = "test-bearer-token-123456"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createRepo(): RemoteStudentRepository {
        val baseUrl = server.url("/").toString()
        val api = RetrofitClientFactory.create(baseUrl) { currentToken }
        return RemoteStudentRepository(
            context = null,
            prefs = null,
            apiProvider = { api },
            baseUrlProvider = { baseUrl }
        )
    }

    @Test
    fun getStudents_sendsBearerHeaderAndMapsDtos() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "id": "7",
                        "NIM": "312210008",
                        "Nama": "Benedict Pepper",
                        "Jurusan": "Teknik Informatika",
                        "Alamat": "Malang",
                        "foto": "a1b2c3.jpg"
                      }
                    ]
                    """.trimIndent()
                )
        )

        val repo = createRepo()
        val result = repo.getStudents()

        assertTrue(result is AppResult.Success)
        val students = (result as AppResult.Success).data
        assertEquals(1, students.size)
        assertEquals(7L, students[0].id)
        assertEquals("312210008", students[0].nim)
        assertTrue(students[0].photoUrl.endsWith("/uploads/a1b2c3.jpg"))

        val recorded = server.takeRequest()
        assertEquals("Bearer test-bearer-token-123456", recorded.getHeader("Authorization"))
        assertEquals("/mahasiswa.php", recorded.path)
    }

    @Test
    fun getStudents_maps401ToUnauthorizedError() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"status":"gagal","pesan":"Autentikasi diperlukan."}""")
        )

        val result = createRepo().getStudents()
        assertTrue(result is AppResult.Error)
        val err = result as AppResult.Error
        assertTrue(err.isUnauthorized)
        assertEquals("Autentikasi diperlukan.", err.message)
    }

    @Test
    fun createStudent_maps409ToDuplicateNim() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setBody("""{"status":"gagal","pesan":"NIM sudah terdaftar."}""")
        )

        val result = createRepo().createStudent(
            nim = "312210001",
            name = "Alfond",
            major = "Teknik Informatika",
            address = "Malang",
            photoUri = null
        )
        assertTrue(result is AppResult.Error)
        val err = result as AppResult.Error
        assertTrue(err.isDuplicateNim)
        assertEquals("NIM sudah terdaftar.", err.message)
    }

    @Test
    fun deleteStudent_maps404ToNotFound() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setBody("""{"status":"gagal","pesan":"Data mahasiswa tidak ditemukan."}""")
        )

        val result = createRepo().deleteStudent(999L)
        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).isNotFound)
    }

    @Test
    fun login_extractsBearerToken() = runTest {
        currentToken = ""
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"status":"sukses","pesan":"Login berhasil.","token":"tok_abc123","user":{"id":1,"username":"admin"}}""")
        )

        val result = createRepo().login("admin", "admin123")
        assertTrue(result is AppResult.Success)
        assertEquals("tok_abc123", (result as AppResult.Success).data)
    }

    @Test
    fun updateStudent_sendsRemovePhotoFlag() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": "sukses",
                      "pesan": "Data berhasil diupdate.",
                      "data": {
                        "id": "5",
                        "NIM": "312210021",
                        "Nama": "Rivian",
                        "Jurusan": "Teknik Informatika",
                        "Alamat": "Malang",
                        "foto": ""
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = createRepo().updateStudent(
            id = 5L,
            nim = "312210021",
            name = "Rivian",
            major = "Teknik Informatika",
            address = "Malang",
            newPhotoUri = null,
            removePhoto = true
        )
        assertTrue(result is AppResult.Success)
        val bodyText = server.takeRequest().body.readUtf8()
        assertTrue(bodyText.contains("name=\"remove_foto\""))
        assertTrue(bodyText.contains("\r\n\r\n1\r\n"))
    }
}
