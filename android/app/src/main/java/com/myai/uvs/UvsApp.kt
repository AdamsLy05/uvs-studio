package com.myai.uvs

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.myai.uvs.data.DeepSeekClient
import com.myai.uvs.data.DraftStore
import com.myai.uvs.data.ParseUseCase
import com.myai.uvs.data.SecureKeyStore
import com.myai.uvs.data.SettingsStore
import com.myai.uvs.data.local.ProjectRepository
import com.myai.uvs.data.local.UvsDatabase

class UvsApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {

    val keyStore = SecureKeyStore(context)
    val settings = SettingsStore(context)
    val draftStore = DraftStore(context)

    private val database: UvsDatabase = Room.databaseBuilder(context, UvsDatabase::class.java, "uvs.db")
        .fallbackToDestructiveMigration()
        .build()

    val projects = ProjectRepository(database.projectDao())

    private val client = DeepSeekClient { keyStore.load() }

    val parseUseCase = ParseUseCase(client)

    val deepSeek: DeepSeekClient get() = client
}
