package com.example.unsolvedvault.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val questionText: String,
    val mathFormula: String = "",
    val subject: String,
    val chapter: String,
    val source: String,
    val difficulty: String,
    val stuckReason: String,
    val customTags: String = "",
    val status: String = "Unsolved",
    val imagePath: String? = null,
    val audioPath: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val nextReviewAt: Long = System.currentTimeMillis() + 86_400_000L,
    val reviewStage: Int = 1
)
