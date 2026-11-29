package io.github.bennypepper.webserviceapp.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.bennypepper.webserviceapp.data.model.Student

@Entity(
    tableName = "demo_students",
    indices = [Index(value = ["nim"], unique = true)]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val nim: String,
    val name: String,
    val major: String,
    val address: String,
    val photoPath: String = ""
) {
    fun toModel(): Student = Student(
        id = id,
        nim = nim,
        name = name,
        major = major,
        address = address,
        photoUrl = photoPath
    )
}
