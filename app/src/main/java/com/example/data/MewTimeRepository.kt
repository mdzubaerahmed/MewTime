package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class MewTimeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing MewTime data.")
    }

    private fun checkUserMatch(userId: String) {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user operation." }
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        userId: String,
        operationType: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureDefaultProfile(userId: String, fallbackName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            val docRef = db.collection("users").document(userId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = fallbackName?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: "Mew User"
                val payload = mapOf(
                    "userId" to userId,
                    "name" to safeName,
                    "birth" to "",
                    "institute" to "",
                    "session" to "",
                    "dept" to "",
                    "remindMinutes" to 15L,
                    "soundEnabled" to true,
                    "mewMode" to "focus",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile> = flow {
        checkUserMatch(userId)
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(userId = userId)
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    fun observeRoutines(userId: String): Flow<List<RoutineItem>> = flow {
        checkUserMatch(userId)
        val path = "users/$userId/routines"
        emitAll(
            db.collection("users").document(userId).collection("routines")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoutineItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<RoutineItem> { it.dayOfWeek }.thenBy { it.startTime })
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeLessons(userId: String): Flow<List<LessonLog>> = flow {
        checkUserMatch(userId)
        val path = "users/$userId/lessons"
        emitAll(
            db.collection("users").document(userId).collection("lessons")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LessonLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.date }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSemestersWithCourses(userId: String): Flow<List<SemesterWithCourses>> = flow {
        checkUserMatch(userId)
        val semPath = "users/$userId/semesters"
        emitAll(
            db.collection("users").document(userId).collection("semesters")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Semester::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .flatMapLatest { semesters ->
                    if (semesters.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        val courseFlows = semesters.map { semester ->
                            val coursesPath = "users/$userId/semesters/${semester.id}/courses"
                            db.collection("users").document(userId)
                                .collection("semesters").document(semester.id)
                                .collection("courses")
                                .snapshots()
                                .map { snap ->
                                    val courses = snap.toObjects(
                                        Course::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    ).sortedBy { it.name.lowercase() }
                                    SemesterWithCourses(semester, courses)
                                }
                                .logFirestoreErrors(userId, OperationType.LIST, coursesPath)
                        }
                        combine(courseFlows) { it.toList() }
                    }
                }
                .logFirestoreErrors(userId, OperationType.LIST, semPath)
        )
    }

    fun observeEvents(userId: String): Flow<List<PersonalEvent>> = flow {
        checkUserMatch(userId)
        val path = "users/$userId/events"
        emitAll(
            db.collection("users").document(userId).collection("events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PersonalEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.date }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun updateMewMode(userId: String, modeKey: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            require(modeKey in setOf("focus", "night", "sunrise")) { "Invalid Mew Mode" }
            db.collection("users").document(userId)
                .update(
                    mapOf(
                        "mewMode" to modeKey,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        name: String,
        birth: String,
        institute: String,
        session: String,
        dept: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 60) { "Name must be 1–60 characters" }
            val cleanBirth = birth.trim()
            require(cleanBirth.isEmpty() || DATE_REGEX.matches(cleanBirth)) { "Birth date must be YYYY-MM-DD" }
            db.collection("users").document(userId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "birth" to cleanBirth,
                        "institute" to institute.trim().take(100),
                        "session" to session.trim().take(50),
                        "dept" to dept.trim().take(80),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        remindMinutes: Long,
        soundEnabled: Boolean,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            require(remindMinutes in setOf(5L, 10L, 15L, 30L, 60L)) { "Unsupported reminder interval" }
            db.collection("users").document(userId)
                .update(
                    mapOf(
                        "remindMinutes" to remindMinutes,
                        "soundEnabled" to soundEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRoutine(
        userId: String,
        subject: String,
        dayOfWeek: Long,
        startTime: String,
        endTime: String,
    ): Result<Unit> {
        var path = "users/$userId/routines"
        return try {
            checkUserMatch(userId)
            val cleanSubject = subject.trim()
            require(cleanSubject.isNotEmpty() && cleanSubject.length <= 120) { "Subject is required (max 120 chars)" }
            require(dayOfWeek in 0L..6L) { "Day must be between Sunday and Saturday" }
            require(TIME_REGEX.matches(startTime) && TIME_REGEX.matches(endTime)) { "Times must use HH:mm format" }

            val docRef = db.collection("users").document(userId).collection("routines").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "subject" to cleanSubject,
                    "dayOfWeek" to dayOfWeek,
                    "startTime" to startTime,
                    "endTime" to endTime,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRoutine(userId: String, routineId: String): Result<Unit> {
        val path = "users/$userId/routines/$routineId"
        return try {
            checkUserMatch(userId)
            require(routineId.isNotBlank()) { "Invalid routine ID" }
            db.collection("users").document(userId).collection("routines").document(routineId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addLesson(
        userId: String,
        date: String,
        subject: String,
        topic: String,
        notes: String,
        links: List<String>,
        attachmentNames: List<String>,
        attachmentPaths: List<String>,
    ): Result<Unit> {
        var path = "users/$userId/lessons"
        return try {
            checkUserMatch(userId)
            require(DATE_REGEX.matches(date)) { "Date must be YYYY-MM-DD" }
            val cleanSubject = subject.trim()
            val cleanTopic = topic.trim()
            require(cleanSubject.isNotEmpty() && cleanSubject.length <= 120) { "Subject is required (max 120 chars)" }
            require(cleanTopic.isNotEmpty() && cleanTopic.length <= 200) { "Topic is required (max 200 chars)" }
            require(attachmentNames.size == attachmentPaths.size && attachmentNames.size <= 10) {
                "Up to 10 attachments allowed"
            }

            val docRef = db.collection("users").document(userId).collection("lessons").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "date" to date,
                    "subject" to cleanSubject,
                    "topic" to cleanTopic,
                    "notes" to notes.trim().take(4000),
                    "links" to links.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
                    "attachmentNames" to attachmentNames.take(10),
                    "attachmentPaths" to attachmentPaths.take(10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(userId: String, lessonId: String): Result<Unit> {
        val path = "users/$userId/lessons/$lessonId"
        return try {
            checkUserMatch(userId)
            require(lessonId.isNotBlank()) { "Invalid lesson ID" }
            db.collection("users").document(userId).collection("lessons").document(lessonId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSemester(userId: String, name: String): Result<Unit> {
        var path = "users/$userId/semesters"
        return try {
            checkUserMatch(userId)
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 100) { "Semester name is required (max 100 chars)" }
            val docRef = db.collection("users").document(userId).collection("semesters").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "name" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSemester(userId: String, semesterId: String): Result<Unit> {
        val path = "users/$userId/semesters/$semesterId"
        return try {
            checkUserMatch(userId)
            require(semesterId.isNotBlank()) { "Invalid semester ID" }
            val semRef = db.collection("users").document(userId).collection("semesters").document(semesterId)
            val courses = semRef.collection("courses").get().await()
            for (courseDoc in courses.documents) {
                courseDoc.reference.delete().await()
            }
            semRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addCourse(
        userId: String,
        semesterId: String,
        name: String,
        examDate: String,
        syllabus: String,
        link: String,
    ): Result<Unit> {
        var path = "users/$userId/semesters/$semesterId/courses"
        return try {
            checkUserMatch(userId)
            require(semesterId.isNotBlank()) { "Invalid semester ID" }
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 120) { "Course name is required (max 120 chars)" }
            val cleanExamDate = examDate.trim()
            require(cleanExamDate.isEmpty() || DATE_REGEX.matches(cleanExamDate)) { "Exam date must be YYYY-MM-DD" }

            val docRef = db.collection("users").document(userId)
                .collection("semesters").document(semesterId)
                .collection("courses").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "semesterId" to semesterId,
                    "name" to cleanName,
                    "examDate" to cleanExamDate,
                    "syllabus" to syllabus.trim().take(4000),
                    "link" to link.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCourse(userId: String, semesterId: String, courseId: String): Result<Unit> {
        val path = "users/$userId/semesters/$semesterId/courses/$courseId"
        return try {
            checkUserMatch(userId)
            require(semesterId.isNotBlank() && courseId.isNotBlank()) { "Invalid course ID" }
            db.collection("users").document(userId)
                .collection("semesters").document(semesterId)
                .collection("courses").document(courseId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addEvent(userId: String, date: String, title: String): Result<Unit> {
        var path = "users/$userId/events"
        return try {
            checkUserMatch(userId)
            require(DATE_REGEX.matches(date)) { "Event date must be YYYY-MM-DD" }
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "Title is required (max 160 chars)" }
            val docRef = db.collection("users").document(userId).collection("events").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "date" to date,
                    "title" to cleanTitle,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> {
        val path = "users/$userId/events/$eventId"
        return try {
            checkUserMatch(userId)
            require(eventId.isNotBlank()) { "Invalid event ID" }
            db.collection("users").document(userId).collection("events").document(eventId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun exportBackupJson(data: MewTimeData): String {
        val root = JSONObject()
        root.put("profile", JSONObject().apply {
            put("name", data.profile.name)
            put("birth", data.profile.birth)
            put("institute", data.profile.institute)
            put("session", data.profile.session)
            put("dept", data.profile.dept)
        })
        root.put("settings", JSONObject().apply {
            put("remind", data.profile.remindMinutes)
            put("sound", data.profile.soundEnabled)
            put("mode", data.profile.mewMode)
        })
        root.put("routine", JSONArray().apply {
            data.routines.forEach { r ->
                put(JSONObject().apply {
                    put("subject", r.subject)
                    put("day", r.dayOfWeek)
                    put("start", r.startTime)
                    put("end", r.endTime)
                })
            }
        })
        root.put("lessons", JSONArray().apply {
            data.lessons.forEach { l ->
                put(JSONObject().apply {
                    put("date", l.date)
                    put("subject", l.subject)
                    put("topic", l.topic)
                    put("notes", l.notes)
                    put("links", JSONArray(l.links))
                    put("attachmentNames", JSONArray(l.attachmentNames))
                    put("attachmentPaths", JSONArray(l.attachmentPaths))
                })
            }
        })
        root.put("semesters", JSONArray().apply {
            data.semesters.forEach { swc ->
                put(JSONObject().apply {
                    put("name", swc.semester.name)
                    put("courses", JSONArray().apply {
                        swc.courses.forEach { c ->
                            put(JSONObject().apply {
                                put("name", c.name)
                                put("examDate", c.examDate)
                                put("syllabus", c.syllabus)
                                put("link", c.link)
                            })
                        }
                    })
                })
            }
        })
        root.put("events", JSONArray().apply {
            data.events.forEach { ev ->
                put(JSONObject().apply {
                    put("date", ev.date)
                    put("title", ev.title)
                })
            }
        })
        return root.toString(2)
    }

    suspend fun importBackupJson(userId: String, jsonText: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            val root = JSONObject(jsonText)
            val profileObj = root.optJSONObject("profile")
            val settingsObj = root.optJSONObject("settings")

            if (profileObj != null) {
                val pName = profileObj.optString("name", "Mew User").trim().ifEmpty { "Mew User" }.take(60)
                val pBirth = profileObj.optString("birth", "").trim()
                val validBirth = if (DATE_REGEX.matches(pBirth)) pBirth else ""
                updateProfile(
                    userId = userId,
                    name = pName,
                    birth = validBirth,
                    institute = profileObj.optString("institute", ""),
                    session = profileObj.optString("session", ""),
                    dept = profileObj.optString("dept", ""),
                )
            }
            if (settingsObj != null) {
                val rawRemind = settingsObj.optLong("remind", 15L)
                val remind = if (rawRemind in setOf(5L, 10L, 15L, 30L, 60L)) rawRemind else 15L
                val sound = settingsObj.optBoolean("sound", true)
                val mode = settingsObj.optString("mode", "focus").let {
                    if (it in setOf("focus", "night", "sunrise")) it else "focus"
                }
                updateSettings(userId, remind, sound)
                updateMewMode(userId, mode)
            }

            val routineArr = root.optJSONArray("routine")
            if (routineArr != null) {
                for (i in 0 until routineArr.length()) {
                    val obj = routineArr.optJSONObject(i) ?: continue
                    val subject = obj.optString("subject", "").trim()
                    val day = obj.optLong("day", obj.optLong("dayOfWeek", 0L)).coerceIn(0L, 6L)
                    val start = obj.optString("start", obj.optString("startTime", "09:00"))
                    val end = obj.optString("end", obj.optString("endTime", "10:00"))
                    if (subject.isNotEmpty() && TIME_REGEX.matches(start) && TIME_REGEX.matches(end)) {
                        addRoutine(userId, subject, day, start, end)
                    }
                }
            }

            val lessonsArr = root.optJSONArray("lessons")
            if (lessonsArr != null) {
                for (i in 0 until lessonsArr.length()) {
                    val obj = lessonsArr.optJSONObject(i) ?: continue
                    val date = obj.optString("date", "")
                    val subject = obj.optString("subject", "").trim()
                    val topic = obj.optString("topic", "").trim()
                    val notes = obj.optString("notes", "")
                    val linksArr = obj.optJSONArray("links")
                    val links = mutableListOf<String>()
                    if (linksArr != null) {
                        for (j in 0 until linksArr.length()) {
                            linksArr.optString(j).takeIf { it.isNotBlank() }?.let { links.add(it) }
                        }
                    }
                    if (DATE_REGEX.matches(date) && subject.isNotEmpty() && topic.isNotEmpty()) {
                        addLesson(
                            userId = userId,
                            date = date,
                            subject = subject,
                            topic = topic,
                            notes = notes,
                            links = links,
                            attachmentNames = emptyList(),
                            attachmentPaths = emptyList(),
                        )
                    }
                }
            }

            val semArr = root.optJSONArray("semesters")
            if (semArr != null) {
                for (i in 0 until semArr.length()) {
                    val semObj = semArr.optJSONObject(i) ?: continue
                    val semName = semObj.optString("name", "").trim()
                    if (semName.isEmpty()) continue
                    val semRef = db.collection("users").document(userId).collection("semesters").document()
                    semRef.set(
                        mapOf(
                            "userId" to userId,
                            "name" to semName.take(100),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    val coursesArr = semObj.optJSONArray("courses")
                    if (coursesArr != null) {
                        for (j in 0 until coursesArr.length()) {
                            val cObj = coursesArr.optJSONObject(j) ?: continue
                            val cName = cObj.optString("name", "").trim()
                            if (cName.isEmpty()) continue
                            val examDate = cObj.optString("examDate", "").trim()
                            val safeExam = if (DATE_REGEX.matches(examDate)) examDate else ""
                            addCourse(
                                userId = userId,
                                semesterId = semRef.id,
                                name = cName,
                                examDate = safeExam,
                                syllabus = cObj.optString("syllabus", ""),
                                link = cObj.optString("link", ""),
                            )
                        }
                    }
                }
            }

            val eventsArr = root.optJSONArray("events")
            if (eventsArr != null) {
                for (i in 0 until eventsArr.length()) {
                    val obj = eventsArr.optJSONObject(i) ?: continue
                    val date = obj.optString("date", "")
                    val title = obj.optString("title", "").trim()
                    if (DATE_REGEX.matches(date) && title.isNotEmpty()) {
                        addEvent(userId, date, title)
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun eraseAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            checkUserMatch(userId)
            val userDoc = db.collection("users").document(userId)

            val routines = userDoc.collection("routines").get().await()
            for (d in routines.documents) d.reference.delete().await()

            val lessons = userDoc.collection("lessons").get().await()
            for (d in lessons.documents) d.reference.delete().await()

            val events = userDoc.collection("events").get().await()
            for (d in events.documents) d.reference.delete().await()

            val semesters = userDoc.collection("semesters").get().await()
            for (sem in semesters.documents) {
                val courses = sem.reference.collection("courses").get().await()
                for (c in courses.documents) c.reference.delete().await()
                sem.reference.delete().await()
            }

            userDoc.update(
                mapOf(
                    "name" to "Mew User",
                    "birth" to "",
                    "institute" to "",
                    "session" to "",
                    "dept" to "",
                    "remindMinutes" to 15L,
                    "soundEnabled" to true,
                    "mewMode" to "focus",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
        val TIME_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    }
}
