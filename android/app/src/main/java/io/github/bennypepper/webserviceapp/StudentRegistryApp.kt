package io.github.bennypepper.webserviceapp

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import io.github.bennypepper.webserviceapp.data.local.AppDatabase
import io.github.bennypepper.webserviceapp.data.local.SessionPreferences
import io.github.bennypepper.webserviceapp.data.repository.RepositoryRouter

class StudentRegistryApp : Application() {

    lateinit var sessionPreferences: SessionPreferences
        private set

    lateinit var repository: RepositoryRouter
        private set

    override fun onCreate() {
        super.onCreate()
        sessionPreferences = SessionPreferences(this)
        AppCompatDelegate.setDefaultNightMode(sessionPreferences.nightMode)
        val db = AppDatabase.getInstance(this)
        repository = RepositoryRouter.create(this, sessionPreferences, db.studentDao())
    }
}
