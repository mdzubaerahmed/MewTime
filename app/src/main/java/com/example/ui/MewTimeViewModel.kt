package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MewTimeData
import com.example.data.MewTimeRepository
import com.example.data.UiState
import com.example.ui.theme.MewMode
import com.example.util.MewYearMonth
import com.example.util.todayDateKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MewTimeViewModel(
    private val repository: MewTimeRepository,
    val currentUserId: String,
    initialDisplayName: String?,
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(todayDateKey())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _calendarMonth = MutableStateFlow(MewYearMonth.now())
    val calendarMonth: StateFlow<MewYearMonth> = _calendarMonth.asStateFlow()

    private val _shareMode = MutableStateFlow(false)
    val shareMode: StateFlow<Boolean> = _shareMode.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _confettiCount = MutableStateFlow(0)
    val confettiCount: StateFlow<Int> = _confettiCount.asStateFlow()

    private val _meowCount = MutableStateFlow(0)
    val meowCount: StateFlow<Int> = _meowCount.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile(currentUserId, initialDisplayName)
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "Failed to initialize profile")
                }
        }
    }

    val uiState: StateFlow<UiState<MewTimeData>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeRoutines(currentUserId),
        repository.observeLessons(currentUserId),
        repository.observeSemestersWithCourses(currentUserId),
        repository.observeEvents(currentUserId),
    ) { profile, routines, lessons, semesters, events ->
        MewTimeData(
            profile = profile,
            routines = routines,
            lessons = lessons,
            semesters = semesters,
            events = events,
        )
    }
        .map<MewTimeData, UiState<MewTimeData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load MewTime data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    fun selectDate(dateKey: String) {
        _selectedDate.value = dateKey
    }

    fun shiftMonth(delta: Long) {
        _calendarMonth.value = _calendarMonth.value.plusMonths(delta)
    }

    fun setShareMode(enabled: Boolean) {
        _shareMode.value = enabled
    }

    fun prepareShareToday() {
        val today = todayDateKey()
        _selectedDate.value = today
        _calendarMonth.value = MewYearMonth.now()
        _shareMode.value = true
        _toastMessages.tryEmit("Share view ready 🌐")
    }

    fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun triggerMeow() {
        _meowCount.value += 1
    }

    fun setMewMode(mode: MewMode) {
        viewModelScope.launch {
            repository.updateMewMode(currentUserId, mode.key)
                .onSuccess { _toastMessages.tryEmit("${mode.label} mode on") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to switch mode") }
        }
    }

    fun saveProfile(
        name: String,
        birth: String,
        institute: String,
        session: String,
        dept: String,
    ) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, name, birth, institute, session, dept)
                .onSuccess { _toastMessages.tryEmit("Profile saved") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not save profile") }
        }
    }

    fun saveSettings(remindMinutes: Long, soundEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(currentUserId, remindMinutes, soundEnabled)
                .onSuccess { _toastMessages.tryEmit("Settings saved") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not save settings") }
        }
    }

    fun addRoutine(subject: String, dayOfWeek: Long, startTime: String, endTime: String) {
        viewModelScope.launch {
            repository.addRoutine(currentUserId, subject, dayOfWeek, startTime, endTime)
                .onSuccess {
                    _confettiCount.value += 1
                    _meowCount.value += 1
                    _toastMessages.tryEmit("Class added 🐾")
                }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not add class") }
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            repository.deleteRoutine(currentUserId, routineId)
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not delete class") }
        }
    }

    fun addLesson(
        date: String,
        subject: String,
        topic: String,
        notes: String,
        links: List<String>,
        attachmentNames: List<String>,
        attachmentPaths: List<String>,
    ) {
        viewModelScope.launch {
            repository.addLesson(
                userId = currentUserId,
                date = date,
                subject = subject,
                topic = topic,
                notes = notes,
                links = links,
                attachmentNames = attachmentNames,
                attachmentPaths = attachmentPaths,
            )
                .onSuccess {
                    _confettiCount.value += 1
                    _toastMessages.tryEmit("Lesson saved 📚")
                }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not save lesson") }
        }
    }

    fun deleteLesson(lessonId: String) {
        viewModelScope.launch {
            repository.deleteLesson(currentUserId, lessonId)
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not delete lesson") }
        }
    }

    fun addSemester(name: String) {
        viewModelScope.launch {
            repository.addSemester(currentUserId, name)
                .onSuccess { _toastMessages.tryEmit("Semester added") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not add semester") }
        }
    }

    fun deleteSemester(semesterId: String) {
        viewModelScope.launch {
            repository.deleteSemester(currentUserId, semesterId)
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not delete semester") }
        }
    }

    fun addCourse(
        semesterId: String,
        name: String,
        examDate: String,
        syllabus: String,
        link: String,
    ) {
        viewModelScope.launch {
            repository.addCourse(currentUserId, semesterId, name, examDate, syllabus, link)
                .onSuccess {
                    _confettiCount.value += 1
                    _toastMessages.tryEmit("Course added")
                }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not add course") }
        }
    }

    fun deleteCourse(semesterId: String, courseId: String) {
        viewModelScope.launch {
            repository.deleteCourse(currentUserId, semesterId, courseId)
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not delete course") }
        }
    }

    fun addEvent(date: String, title: String) {
        viewModelScope.launch {
            repository.addEvent(currentUserId, date, title)
                .onSuccess { _toastMessages.tryEmit("Event added") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not add event") }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(currentUserId, eventId)
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not delete event") }
        }
    }

    fun buildBackupJson(data: MewTimeData): String = repository.exportBackupJson(data)

    fun restoreBackupJson(jsonText: String) {
        viewModelScope.launch {
            repository.importBackupJson(currentUserId, jsonText)
                .onSuccess {
                    _confettiCount.value += 1
                    _toastMessages.tryEmit("Backup restored 🐾")
                }
                .onFailure { _toastMessages.tryEmit("This file is not a valid backup") }
        }
    }

    fun eraseAllData() {
        viewModelScope.launch {
            repository.eraseAllUserData(currentUserId)
                .onSuccess { _toastMessages.tryEmit("All MewTime data erased") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Could not erase data") }
        }
    }
}
