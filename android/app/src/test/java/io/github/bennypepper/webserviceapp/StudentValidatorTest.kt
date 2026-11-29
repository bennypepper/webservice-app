package io.github.bennypepper.webserviceapp

import io.github.bennypepper.webserviceapp.data.model.ServerUrlValidator
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.data.model.StudentFilter
import io.github.bennypepper.webserviceapp.data.model.StudentInitials
import io.github.bennypepper.webserviceapp.data.model.StudentValidator
import io.github.bennypepper.webserviceapp.data.model.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentValidatorTest {

    @Test
    fun validate_acceptsValidStudent() {
        val result = StudentValidator.validate(
            nim = "312210008",
            name = "Benedict Michael Pepper",
            major = "Teknik Informatika",
            address = "Jl. Villa Puncak Tidar, Malang"
        )
        assertTrue(result.isValid)
        assertNull(result.nimError)
        assertNull(result.nameError)
        assertNull(result.majorError)
        assertNull(result.addressError)
    }

    @Test
    fun validate_rejectsEmptyAndMalformedFields() {
        val empty = StudentValidator.validate("  ", "", "", "")
        assertFalse(empty.isValid)
        assertEquals(ValidationError.NIM_REQUIRED, empty.nimError)
        assertEquals(ValidationError.NAME_REQUIRED, empty.nameError)
        assertEquals(ValidationError.MAJOR_REQUIRED, empty.majorError)
        assertEquals(ValidationError.ADDRESS_REQUIRED, empty.addressError)

        val invalidNim = StudentValidator.validate("3122' OR '1'='1", "Valid", "TI", "Malang")
        assertEquals(ValidationError.NIM_INVALID, invalidNim.nimError)

        val tooLong = StudentValidator.validate(
            nim = "312210001",
            name = "A".repeat(101),
            major = "B".repeat(101),
            address = "C".repeat(501)
        )
        assertEquals(ValidationError.NAME_TOO_LONG, tooLong.nameError)
        assertEquals(ValidationError.MAJOR_TOO_LONG, tooLong.majorError)
        assertEquals(ValidationError.ADDRESS_TOO_LONG, tooLong.addressError)
    }

    @Test
    fun initials_handlesMultiWordSingleWordAndBlank() {
        assertEquals("BP", StudentInitials.fromName("Benedict Pepper"))
        assertEquals("AM", StudentInitials.fromName("  Alfond   Manuel Joseph "))
        assertEquals("ST", StudentInitials.fromName("Steven"))
        assertEquals("?", StudentInitials.fromName("   "))
        assertEquals("?", StudentInitials.fromName(null))
    }

    @Test
    fun filter_matchesQueryAndMajorCombined() {
        val list = listOf(
            Student(1, "312210001", "Alfond Manuel", "Teknik Informatika", "Tidar"),
            Student(2, "312210027", "Steven Surya", "Sistem Informasi", "Ijen"),
            Student(3, "312310004", "Clarissa Tan", "Desain Komunikasi Visual", "Soekarno Hatta")
        )

        assertEquals(
            listOf("Desain Komunikasi Visual", "Sistem Informasi", "Teknik Informatika"),
            StudentFilter.extractMajors(list)
        )
        assertEquals(1, StudentFilter.filter(list, "312210027", null).size)
        assertEquals(1, StudentFilter.filter(list, "tidar", "Teknik Informatika").size)
        assertEquals(0, StudentFilter.filter(list, "tidar", "Sistem Informasi").size)
        assertEquals(3, StudentFilter.filter(list, "", null).size)
    }

    @Test
    fun serverUrlValidator_enforcesHttpsExceptLocalLoopback() {
        assertEquals("https://api.example.com/", ServerUrlValidator.normalizeOrNull("https://api.example.com"))
        assertEquals("http://10.0.2.2:8080/", ServerUrlValidator.normalizeOrNull("http://10.0.2.2:8080"))
        assertEquals("http://localhost:8080/", ServerUrlValidator.normalizeOrNull("http://localhost:8080/"))
        assertEquals("http://127.0.0.1:8080/", ServerUrlValidator.normalizeOrNull("http://127.0.0.1:8080"))

        assertNull(ServerUrlValidator.normalizeOrNull("http://insecure.example.com/"))
        assertNull(ServerUrlValidator.normalizeOrNull("ftp://files.example.com"))
        assertNull(ServerUrlValidator.normalizeOrNull("not-a-url"))
        assertNull(ServerUrlValidator.normalizeOrNull(""))
    }

    @Test
    fun resolvePhotoUrl_handlesFilenamesAndAbsoluteUris() {
        assertEquals(
            "https://api.example.com/uploads/abc123.jpg",
            ServerUrlValidator.resolvePhotoUrl("https://api.example.com/", "abc123.jpg")
        )
        assertEquals(
            "file:///data/user/0/photo.jpg",
            ServerUrlValidator.resolvePhotoUrl("https://api.example.com/", "file:///data/user/0/photo.jpg")
        )
        assertEquals("", ServerUrlValidator.resolvePhotoUrl("https://api.example.com/", "   "))
    }
}
