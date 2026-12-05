package com.example.elearning.data.local.dao

import com.example.elearning.data.repository.AdminQuizRow
import androidx.room.Dao
import androidx.room.Upsert
import androidx.room.Query
import com.example.elearning.data.local.entity.QuestionEntity
import com.example.elearning.data.local.entity.QuizEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {
    @Query("""SELECT q.id, q.title, q.passThresholdPercent, COUNT(p.id) AS questionCount
        FROM quizzes q LEFT JOIN questions p ON p.quizId = q.id
        WHERE q.courseId = :courseId GROUP BY q.id ORDER BY q.id""")
    fun observeAdminQuizzes(courseId: String): Flow<List<AdminQuizRow>>

    @Query("SELECT * FROM quizzes")
    fun observeAll(): Flow<List<QuizEntity>>

    @Query("SELECT * FROM quizzes WHERE courseId = :courseId")
    fun observeByCourse(courseId: String): Flow<List<QuizEntity>>

    @Query("SELECT * FROM quizzes WHERE id = :id")
    fun getQuiz(id: String): Flow<QuizEntity?>

    @Query("SELECT * FROM questions WHERE quizId = :quizId ORDER BY id")
    suspend fun getQuestions(quizId: String): List<QuestionEntity>

    @Upsert
    suspend fun insertQuizzes(list: List<QuizEntity>): List<Long>

    @Upsert
    suspend fun insertQuestions(list: List<QuestionEntity>): List<Long>

    @Query("DELETE FROM quizzes WHERE id IN (:ids)")
    suspend fun deleteQuizzes(ids: List<String>): Int

    @Query("DELETE FROM questions WHERE id IN (:ids)")
    suspend fun deleteQuestions(ids: List<String>): Int

    @Query("SELECT * FROM questions ORDER BY quizId, id")
    suspend fun allQuestions(): List<QuestionEntity>
}
