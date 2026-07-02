package com.autoclicker.app

import android.app.Application
import com.autoclicker.app.data.AppDatabase
import com.autoclicker.app.data.MacroRepository

/** Application-scoped service locator. Holds the singleton [MacroRepository]. */
class AutoClickerApp : Application() {
    val repository: MacroRepository by lazy {
        MacroRepository(AppDatabase.get(this).macroDao())
    }
}
