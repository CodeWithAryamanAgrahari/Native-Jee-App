package com.example.unsolvedvault.utils

import android.content.Context
import android.net.Uri
import com.example.unsolvedvault.data.QuestionEntity
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
    fun exportToJson(context: Context, uri: Uri, questions: List<QuestionEntity>) {
        val array = JSONArray()
        questions.forEach { q ->
            val obj = JSONObject().apply {
                put("title", q.title)
                put("questionText", q.questionText)
                put("mathFormula", q.mathFormula)
                put("subject", q.subject)
                put("chapter", q.chapter)
                put("source", q.source)
                put("difficulty", q.difficulty)
                put("stuckReason", q.stuckReason)
                put("customTags", q.customTags)
                put("status", q.status)
                put("notes", q.notes)
                put("createdAt", q.createdAt)
                put("nextReviewAt", q.nextReviewAt)
                put("reviewStage", q.reviewStage)
            }
            array.put(obj)
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(array.toString(2).toByteArray())
        }
    }

    fun importFromJson(context: Context, uri: Uri): List<QuestionEntity> {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return emptyList()
        val array = JSONArray(text)
        val result = mutableListOf<QuestionEntity>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                QuestionEntity(
                    title = obj.optString("title", "Imported Question"),
                    questionText = obj.optString("questionText", ""),
                    mathFormula = obj.optString("mathFormula", ""),
                    subject = obj.optString("subject", "General"),
                    chapter = obj.optString("chapter", ""),
                    source = obj.optString("source", ""),
                    difficulty = obj.optString("difficulty", "Medium"),
                    stuckReason = obj.optString("stuckReason", "Concept Gap"),
                    customTags = obj.optString("customTags", ""),
                    status = obj.optString("status", "Unsolved"),
                    notes = obj.optString("notes", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    nextReviewAt = obj.optLong("nextReviewAt", System.currentTimeMillis() + 86_400_000L),
                    reviewStage = obj.optInt("reviewStage", 1)
                )
            )
        }
        return result
    }
}
