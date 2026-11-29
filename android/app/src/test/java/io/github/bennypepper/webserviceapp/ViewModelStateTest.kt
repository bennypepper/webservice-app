package io.github.bennypepper.webserviceapp

import android.net.Uri
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.AppResult
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.data.model.ValidationError
import io.github.bennypepper.webserviceapp.data.repository.StudentRepository
import io.github.bennypepper.webserviceapp.ui.form.FormSuccessType
import io.github.bennypepper.webserviceapp.ui.form.StudentFormViewModel
import io.github.bennypepper.webserviceapp.ui.login.LoginViewModel
import io.github.bennypepper.webserviceapp.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelStateTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeStudentRepository : StudentRepository {
        val items = mutableListOf(
            Student(1L, "312210001", "Alfond Manuel", "Teknik Informatika", "Tidar"),
            Student(2L, "312210027", "Steven Surya", "Sistem Informasi", "Ijen")
        )
        var forceUnauthorized = false
        var loginShouldSucceed = true
        var createCalls = 0

        override suspend fun getStudents(): AppResult<List<Student>> {
            if (forceUnauthorized) {
                return AppResult.Error("Unauthorized", isUnauthorized = true)
            }
            return AppResult.Success(items.toList())
        }

        override suspend fun createStudent(
            nim: String,
            name: String,
            major: String,
            address: String,
            photoUri: Uri?
        ): AppResult<Student> {
            createCalls++
            if (items.any { it.nim == nim.trim() }) {
                return AppResult.Error("Duplicate NIM", isDuplicateNim = true)
            }
            val created = Student(items.size + 1L, nim.trim(), name.trim(), major.trim(), address.trim())
            items.add(0, created)
            return AppResult.Success(created)
        }

        override suspend fun updateStudent(
            id: Long,
            nim: String,
            name: String,
            major: String,
            address: String,
            newPhotoUri: Uri?,
            removePhoto: Boolean
        ): AppResult<Student> {
            val idx = items.indexOfFirst { it.id == id }
            if (idx < 0) return AppResult.Error("Not found", isNotFound = true)
            val updated = Student(id, nim.trim(), name.trim(), major.trim(), address.trim())
            items[idx] = updated
            return AppResult.Success(updated)
        }

        override suspend fun deleteStudent(id: Long): AppResult<Unit> {
            val removed = items.removeAll { it.id == id }
            return if (removed) AppResult.Success(Unit) else AppResult.Error("Not found", isNotFound = true)
        }

        override suspend fun login(username: String, password: String): AppResult<String> {
            return if (loginShouldSucceed) AppResult.Success("tok_123") else AppResult.Error("Bad creds")
        }

        override suspend fun logout() = Unit
    }

    @Test
    fun mainViewModel_preservesSearchAndMajorAcrossReload() = runTest {
        val repo = FakeStudentRepository()
        val vm = MainViewModel(repo)

        vm.loadStudents()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredStudents.size)
        assertEquals(listOf("Sistem Informasi", "Teknik Informatika"), vm.uiState.value.availableMajors)

        vm.selectMajor("Teknik Informatika")
        vm.updateSearchQuery("alfond")
        assertEquals(1, vm.uiState.value.filteredStudents.size)

        // Reload must preserve active search & major filters instead of resetting list.
        vm.loadStudents()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredStudents.size)
        assertEquals("Alfond Manuel", vm.uiState.value.filteredStudents[0].name)

        vm.clearFilters()
        assertEquals(2, vm.uiState.value.filteredStudents.size)
        assertNull(vm.uiState.value.selectedMajor)
        assertEquals("", vm.uiState.value.searchQuery)
    }

    @Test
    fun mainViewModel_setsSessionExpiredOn401() = runTest {
        val repo = FakeStudentRepository().apply { forceUnauthorized = true }
        val vm = MainViewModel(repo)

        vm.loadStudents()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.sessionExpired)
    }

    @Test
    fun studentFormViewModel_validatesBeforeCallingRepository() = runTest {
        val repo = FakeStudentRepository()
        val vm = StudentFormViewModel(repo)

        vm.saveStudent(null, "", "Name", "TI", "Malang", null, false)
        advanceUntilIdle()
        assertEquals(0, repo.createCalls)
        assertEquals(ValidationError.NIM_REQUIRED, vm.uiState.value.validation.nimError)

        // Duplicate NIM surfaced cleanly
        vm.saveStudent(null, "312210001", "Dup", "TI", "Malang", null, false)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isDuplicateNim)

        // New student succeeds
        vm.saveStudent(null, "312310099", "Nadia", "Sistem Informasi", "Malang", null, false)
        advanceUntilIdle()
        assertEquals(FormSuccessType.ADDED, vm.uiState.value.successType)
    }

    @Test
    fun studentFormViewModel_updatesAndDeletes() = runTest {
        val repo = FakeStudentRepository()
        val vm = StudentFormViewModel(repo)

        vm.saveStudent(1L, "312210001", "Alfond Updated", "Teknik Informatika", "Malang", null, false)
        advanceUntilIdle()
        assertEquals(FormSuccessType.UPDATED, vm.uiState.value.successType)

        vm.deleteStudent(1L)
        advanceUntilIdle()
        assertEquals(FormSuccessType.DELETED, vm.uiState.value.successType)
    }

    @Test
    fun loginViewModel_handlesModeAndServerSignIn() = runTest {
        val repo = FakeStudentRepository()
        val vm = LoginViewModel(repo, AppMode.DEMO)

        assertEquals(AppMode.DEMO, vm.uiState.value.mode)
        vm.setMode(AppMode.SERVER)
        assertEquals(AppMode.SERVER, vm.uiState.value.mode)

        vm.signInToServer("", "")
        assertEquals("EMPTY_CREDENTIALS", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.loginSucceeded)

        vm.signInToServer("admin", "admin123")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.loginSucceeded)
    }
}
