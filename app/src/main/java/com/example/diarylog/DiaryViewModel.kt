package com.example.diarylog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DiaryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(
        application,
        DiaryDatabase::class.java, "diary_table"
    ).fallbackToDestructiveMigration() // Important for database changes
        .build()

    private val diaryDao = db.diaryDao()
    val allEntries: Flow<List<DiaryEntry>> = diaryDao.getAllEntries()

    // Added 'audioUri' as the 6th parameter
    fun addEntry(title: String, content: String, category: String, mood: String, imageUri: String?, audioUri: String?, location: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val newEntry = DiaryEntry(
                title = title,
                content = content,
                category = category,
                mood = mood,
                date = System.currentTimeMillis(),
                imagePath = imageUri,
                audioPath = audioUri, // Pass the audio path here
                location = location
            )
            diaryDao.insert(newEntry)
        }
    }

    fun deleteEntry(entry: DiaryEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            diaryDao.delete(entry)
        }
    }
    suspend fun getEntryById(id: Int): DiaryEntry? {
        return withContext(Dispatchers.IO) {
            diaryDao.getEntryById(id)
        }
    }

    // Ensure you have the update function for the Edit feature
    fun updateEntry(entry: DiaryEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            diaryDao.update(entry)
        }
    }
}