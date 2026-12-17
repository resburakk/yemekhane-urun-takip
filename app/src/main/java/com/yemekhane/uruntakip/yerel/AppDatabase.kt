package com.yemekhane.uruntakip.yerel

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Depo::class, Urun::class, Parti::class, Hareket::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): UrunDao

    companion object {
        @Volatile private var ornek: AppDatabase? = null
        fun al(ctx: Context): AppDatabase = ornek ?: synchronized(this) {
            ornek ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "urun_takip.db")
                .build().also { ornek = it }
        }
    }
}
