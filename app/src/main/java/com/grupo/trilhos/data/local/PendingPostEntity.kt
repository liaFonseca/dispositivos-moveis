package com.grupo.trilhos.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.NewPost
import kotlinx.coroutines.flow.Flow

/**
 * Publicação feita sem rede, à espera de ser enviada pelo PublishWorker.
 * Ao contrário da tabela "posts" (cache que pode ser apagada), isto é conteúdo do utilizador.
 * [photoUri] aponta para uma cópia da foto na pasta da app (file://), que não depende da galeria.
 */
@Entity(tableName = "pending_posts")
data class PendingPostEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val title: String,
    val description: String,
    val category: String,
    val type: String,
    val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    val locationName: String?,
    val distanceMeters: Double?,
    val durationSeconds: Int?,
    val difficulty: String?,
    val createdAt: Long,
)

@Dao
interface PendingPostDao {
    @Insert
    suspend fun insert(post: PendingPostEntity): Long

    /** As mais antigas primeiro, para chegarem ao servidor pela ordem em que foram feitas. */
    @Query("SELECT * FROM pending_posts ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingPostEntity>

    @Query("DELETE FROM pending_posts WHERE localId = :localId")
    suspend fun delete(localId: Long)

    /** Quantas estão à espera (para o aviso no feed). */
    @Query("SELECT COUNT(*) FROM pending_posts")
    fun observeCount(): Flow<Int>
}

fun NewPost.toPendingEntity(photoUri: String?) = PendingPostEntity(
    title = title,
    description = description,
    category = category.name,
    type = type.name,
    photoUri = photoUri,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceMeters = distanceMeters,
    durationSeconds = durationSeconds,
    difficulty = difficulty?.name,
    createdAt = System.currentTimeMillis(),
)

fun PendingPostEntity.toNewPost() = NewPost(
    title = title,
    description = description,
    category = Category.valueOf(category),
    type = ContentType.valueOf(type),
    localPhotoUri = photoUri,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceMeters = distanceMeters,
    durationSeconds = durationSeconds,
    difficulty = difficulty?.let { Difficulty.fromApi(it) },
    )
