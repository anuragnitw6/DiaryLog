package com.example.diarylog

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diary_table")
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val category: String,
    val mood: String = "🙂", // Default mood
    val date: Long = System.currentTimeMillis(),
    val imagePath: String? = null, // New: Store the image URI here
    val audioPath: String? = null,
    val location: String? = null // New field
)