package com.oushadhamitra.app.di

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.oushadhamitra.app.data.Db
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.*
import dagger.hilt.*
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}

@dagger.Module
@InstallIn(SingletonComponent::class)
object Module {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context) =
        Room.databaseBuilder(context, Db::class.java, "care.db").addMigrations(Db.migration).build()
}
