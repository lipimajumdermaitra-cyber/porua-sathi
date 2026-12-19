package com.poruasathi.app.di

import android.content.Context
import androidx.room.Room
import com.poruasathi.app.data.local.BookDao
import com.poruasathi.app.data.local.BookPageDao
import com.poruasathi.app.data.local.DoubtMessageDao
import com.poruasathi.app.data.local.FlashcardDao
import com.poruasathi.app.data.local.PoruaSathiDatabase
import com.poruasathi.app.data.local.QuizDao
import com.poruasathi.app.data.local.StudyTaskDao
import com.poruasathi.app.data.local.TextChunkDao
import com.poruasathi.app.data.remote.GeminiApiService
import com.poruasathi.app.domain.TextChunker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        // Deliberately NO HttpLoggingInterceptor to prevent any API key header leakage.
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideGeminiApiService(
        okHttpClient: OkHttpClient,
        json: Json
    ): GeminiApiService {
        return Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PoruaSathiDatabase {
        return Room.databaseBuilder(
            context,
            PoruaSathiDatabase::class.java,
            "porua_sathi.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides fun provideBookDao(db: PoruaSathiDatabase): BookDao = db.bookDao()
    @Provides fun provideBookPageDao(db: PoruaSathiDatabase): BookPageDao = db.bookPageDao()
    @Provides fun provideTextChunkDao(db: PoruaSathiDatabase): TextChunkDao = db.textChunkDao()
    @Provides fun provideFlashcardDao(db: PoruaSathiDatabase): FlashcardDao = db.flashcardDao()
    @Provides fun provideQuizDao(db: PoruaSathiDatabase): QuizDao = db.quizDao()
    @Provides fun provideStudyTaskDao(db: PoruaSathiDatabase): StudyTaskDao = db.studyTaskDao()
    @Provides fun provideDoubtMessageDao(db: PoruaSathiDatabase): DoubtMessageDao = db.doubtMessageDao()

    @Provides
    @Singleton
    fun provideTextChunker(): TextChunker = TextChunker()
}
