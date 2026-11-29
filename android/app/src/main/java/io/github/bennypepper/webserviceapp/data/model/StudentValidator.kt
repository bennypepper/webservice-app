package io.github.bennypepper.webserviceapp.data.model

import java.net.URI
import java.util.Locale

enum class ValidationError {
    NIM_REQUIRED,
    NIM_INVALID,
    NAME_REQUIRED,
    NAME_TOO_LONG,
    MAJOR_REQUIRED,
    MAJOR_TOO_LONG,
    ADDRESS_REQUIRED,
    ADDRESS_TOO_LONG
}

data class StudentValidationResult(
    val nimError: ValidationError? = null,
    val nameError: ValidationError? = null,
    val majorError: ValidationError? = null,
    val addressError: ValidationError? = null
) {
    val isValid: Boolean
        get() = nimError == null && nameError == null && majorError == null && addressError == null
}

object StudentValidator {
    private val NIM_REGEX = Regex("^[A-Za-z0-9._-]{3,15}$")

    fun validate(nim: String, name: String, major: String, address: String): StudentValidationResult {
        val cleanNim = nim.trim()
        val cleanName = name.trim()
        val cleanMajor = major.trim()
        val cleanAddress = address.trim()

        val nimErr = when {
            cleanNim.isEmpty() -> ValidationError.NIM_REQUIRED
            !NIM_REGEX.matches(cleanNim) -> ValidationError.NIM_INVALID
            else -> null
        }

        val nameErr = when {
            cleanName.isEmpty() -> ValidationError.NAME_REQUIRED
            cleanName.length > 100 -> ValidationError.NAME_TOO_LONG
            else -> null
        }

        val majorErr = when {
            cleanMajor.isEmpty() -> ValidationError.MAJOR_REQUIRED
            cleanMajor.length > 100 -> ValidationError.MAJOR_TOO_LONG
            else -> null
        }

        val addressErr = when {
            cleanAddress.isEmpty() -> ValidationError.ADDRESS_REQUIRED
            cleanAddress.length > 500 -> ValidationError.ADDRESS_TOO_LONG
            else -> null
        }

        return StudentValidationResult(
            nimError = nimErr,
            nameError = nameErr,
            majorError = majorErr,
            addressError = addressErr
        )
    }
}

object StudentInitials {
    fun fromName(name: String?): String {
        val clean = name?.trim().orEmpty()
        if (clean.isEmpty()) return "?"
        val parts = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (parts.size >= 2) {
            ("${parts[0][0]}${parts[1][0]}").uppercase(Locale.ROOT)
        } else {
            clean.take(2).uppercase(Locale.ROOT)
        }
    }
}

object StudentFilter {
    fun filter(
        students: List<Student>,
        query: String,
        selectedMajor: String?
    ): List<Student> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        val cleanMajor = selectedMajor?.trim().orEmpty()

        return students.filter { student ->
            val majorMatches = cleanMajor.isEmpty() ||
                student.major.equals(cleanMajor, ignoreCase = true)
            if (!majorMatches) return@filter false

            if (cleanQuery.isEmpty()) return@filter true
            student.nim.lowercase(Locale.ROOT).contains(cleanQuery) ||
                student.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                student.major.lowercase(Locale.ROOT).contains(cleanQuery) ||
                student.address.lowercase(Locale.ROOT).contains(cleanQuery)
        }
    }

    fun extractMajors(students: List<Student>): List<String> {
        return students
            .map { it.major.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
}

object ServerUrlValidator {
    private val LOCAL_HTTP_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

    /**
     * Normalizes and validates a backend base URL.
     * Requires HTTPS for remote hosts, while allowing HTTP only for local dev loopback hosts.
     */
    fun normalizeOrNull(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host.isEmpty()) return null

        val allowedScheme = when (scheme) {
            "https" -> true
            "http" -> host in LOCAL_HTTP_HOSTS
            else -> false
        }
        if (!allowedScheme) return null

        val base = trimmed.trimEnd('/')
        return "$base/"
    }

    fun resolvePhotoUrl(baseUrl: String, photoField: String): String {
        val clean = photoField.trim()
        if (clean.isEmpty()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("file://") || clean.startsWith("content://")) {
            return clean
        }
        val normalizedBase = baseUrl.trimEnd('/')
        return "$normalizedBase/uploads/$clean"
    }
}
