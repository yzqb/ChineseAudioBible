package io.github.yzqb.chineseaudiobible

import android.app.Application
import io.github.yzqb.chineseaudiobible.audio.AudioPackManager
import io.github.yzqb.chineseaudiobible.data.db.BibleDatabase
import io.github.yzqb.chineseaudiobible.data.db.UserDataDatabase
import io.github.yzqb.chineseaudiobible.data.prefs.UserPreferences
import io.github.yzqb.chineseaudiobible.player.BiblePlayerController

class AudioBibleApp : Application() {
    lateinit var bibleDatabase: BibleDatabase
        private set
    lateinit var userDataDatabase: UserDataDatabase
        private set
    lateinit var userPreferences: UserPreferences
        private set
    lateinit var audioPackManager: AudioPackManager
        private set
    lateinit var playerController: BiblePlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        bibleDatabase = BibleDatabase(this)
        userDataDatabase = UserDataDatabase(this, bibleDatabase)
        userPreferences = UserPreferences(this)
        audioPackManager = AudioPackManager(this)
        playerController = BiblePlayerController(
            context = this,
            bibleDatabase = bibleDatabase,
            audioPackManager = audioPackManager,
            userPreferences = userPreferences
        )
    }
}
