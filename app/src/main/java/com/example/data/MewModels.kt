package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Mew User",
    val birth: String = "",
    val institute: String = "",
    val session: String = "",
    val dept: String = "",
    val remindMinutes: Long = 15L,
    val soundEnabled: Boolean = true,
    val mewMode: String = "focus",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoutineItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val dayOfWeek: Long = 0L,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LessonLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val subject: String = "",
    val topic: String = "",
    val notes: String = "",
    val links: List<String> = emptyList(),
    val attachmentNames: List<String> = emptyList(),
    val attachmentPaths: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Semester(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val userId: String = "",
    val semesterId: String = "",
    val name: String = "",
    val examDate: String = "",
    val syllabus: String = "",
    val link: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PersonalEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val title: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class SemesterWithCourses(
    val semester: Semester,
    val courses: List<Course>,
)

data class MewTimeData(
    val profile: UserProfile = UserProfile(),
    val routines: List<RoutineItem> = emptyList(),
    val lessons: List<LessonLog> = emptyList(),
    val semesters: List<SemesterWithCourses> = emptyList(),
    val events: List<PersonalEvent> = emptyList(),
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
