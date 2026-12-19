package com.poruasathi.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        BookPageEntity::class,
        TextChunkEntity::class,
        FlashcardEntity::class,
        QuizAttemptEntity::class,
        WeakTopicEntity::class,
        StudyTaskEntity::class,
        DoubtMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PoruaSathiDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookPageDao(): BookPageDao
    abstract fun textChunkDao(): TextChunkDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun quizDao(): QuizDao
    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun doubtMessageDao(): DoubtMessageDao
}
