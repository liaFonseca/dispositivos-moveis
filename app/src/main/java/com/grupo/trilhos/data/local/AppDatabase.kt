package com.grupo.trilhos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Versão 5: nova tabela pending_posts (publicações feitas sem rede, à espera de envio)

@Database(entities = [PostEntity::class, PendingPostEntity::class], version = 5, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun postDao(): PostDao
    abstract fun pendingPostDao(): PendingPostDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Singleton thread-safe (Lab 5). */
        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "trilhos.db",
                )
                    // Atalho aceitável para o trabalho (a cache pode ser apagada). Ver Lab 8.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
