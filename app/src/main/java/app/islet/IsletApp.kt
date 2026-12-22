package app.islet

import app.islet.core.Texts
import android.app.Application
import app.islet.data.SettingsStore

class IsletApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Texts.init(this)
        SettingsStore.init(this)
    }
}
