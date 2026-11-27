package com.example.unsolvedvault.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.unsolvedvault.data.AppDatabase
import com.example.unsolvedvault.data.QuestionEntity
import com.example.unsolvedvault.utils.BackupManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class QuestionViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).questionDao()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedSubject = MutableStateFlow("All")
    val selectedSubject = _selectedSubject.asStateFlow()

    private val _selectedStatus = MutableStateFlow("All")
    val selectedStatus = _selectedStatus.asStateFlow()

    val allQuestions: StateFlow<List<QuestionEntity>> = dao.getAllQuestions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredQuestions: StateFlow<List<QuestionEntity>> = combine(
        allQuestions, _searchQuery, _selectedSubject, _selectedStatus
    ) { list, query, subject, status ->
        list.filter { q ->
            val matchesQuery = query.isBlank() ||
                q.title.contains(query, true) ||
                q.questionText.contains(query, true) ||
                q.chapter.contains(query, true) ||
                q.customTags.contains(query, true)
            val matchesSubject = subject == "All" || q.subject.equals(subject, true)
            val matchesStatus = status == "All" || q.status.equals(status, true)
            matchesQuery && matchesSubject && matchesStatus
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueQuestions: StateFlow<List<QuestionEntity>> =
        dao.getDueForRevision(System.currentTimeMillis())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSubjectFilter(s: String) { _selectedSubject.value = s }
    fun setStatusFilter(s: String) { _selectedStatus.value = s }

    fun saveQuestion(question: QuestionEntity) {
        viewModelScope.launch {
            dao.insertQuestion(question)
        }
    }

    fun deleteQuestion(question: QuestionEntity) {
        viewModelScope.launch {
            dao.deleteQuestion(question)
        }
    }

    fun advanceSpacedRepetition(question: QuestionEntity, solvedNow: Boolean) {
        viewModelScope.launch {
            val dayMs = 86_400_000L
            val updated = if (solvedNow) {
                when (question.reviewStage) {
                    1 -> question.copy(status = "Reviewing", reviewStage = 2, nextReviewAt = System.currentTimeMillis() + 3 * dayMs)
                    2 -> question.copy(status = "Reviewing", reviewStage = 3, nextReviewAt = System.currentTimeMillis() + 7 * dayMs)
                    else -> question.copy(status = "Solved", reviewStage = 4)
                }
            } else {
                question.copy(status = "Unsolved", reviewStage = 1, nextReviewAt = System.currentTimeMillis() + dayMs)
            }
            dao.updateQuestion(updated)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val snapshot = dao.getAllSnapshot()
            BackupManager.exportToJson(getApplication(), uri, snapshot)
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val imported = BackupManager.importFromJson(getApplication(), uri)
            imported.forEach { dao.insertQuestion(it) }
        }
    }
}
