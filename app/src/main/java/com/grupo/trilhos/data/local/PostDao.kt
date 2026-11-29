package com.grupo.trilhos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PostDao {

    @Query("SELECT * FROM posts ORDER BY feedPosition ASC")
    abstract fun observeFeed(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE id = :id")
    abstract suspend fun getById(id: String): PostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(posts: List<PostEntity>)

    @Query("DELETE FROM posts")
    abstract suspend fun clearAll()

    /** "Full replace" sync, como no Lab 6: limpa a cache e mete o que veio do servidor, numa só transação. */
    @Transaction
    open suspend fun replaceAll(posts: List<PostEntity>) {
        clearAll()
        insertAll(posts)
    }
}
