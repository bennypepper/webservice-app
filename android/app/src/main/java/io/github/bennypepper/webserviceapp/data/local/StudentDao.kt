package io.github.bennypepper.webserviceapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface StudentDao {

    @Query("SELECT * FROM demo_students ORDER BY id DESC")
    suspend fun getAll(): List<StudentEntity>

    @Query("SELECT * FROM demo_students WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StudentEntity?

    @Query("SELECT * FROM demo_students WHERE nim = :nim LIMIT 1")
    suspend fun getByNim(nim: String): StudentEntity?

    @Query("SELECT COUNT(*) FROM demo_students")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(students: List<StudentEntity>)

    @Update
    suspend fun update(student: StudentEntity): Int

    @Query("DELETE FROM demo_students WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
