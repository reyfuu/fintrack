package com.fintrack.app

import android.app.Application
import android.content.Context
import com.fintrack.app.data.FintrackDatabase
import com.fintrack.app.data.ThemePreferences
import com.fintrack.app.data.TransactionRepository

class AppContainer(context: Context) {
    private val database: FintrackDatabase by lazy { FintrackDatabase.getInstance(context) }

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository(database.transactionDao())
    }

    val themePreferences: ThemePreferences by lazy {
        ThemePreferences(context)
    }
}

class FintrackApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
