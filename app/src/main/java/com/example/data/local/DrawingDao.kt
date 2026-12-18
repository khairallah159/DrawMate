package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DrawingDao {
    @Query("SELECT * FROM drawings ORDER BY lastOpenedAt DESC")
    fun observeAllDrawings(): Flow<List<DrawingEntity>>

    @Query("SELECT * FROM drawings WHERE id = :id LIMIT 1")
    fun observeDrawing(id: Long): Flow<DrawingEntity?>

    @Query("SELECT * FROM drawings WHERE id = :id LIMIT 1")
    suspend fun getDrawingById(id: Long): DrawingEntity?

    @Query("SELECT COUNT(*) FROM drawings")
    suspend fun getDrawingCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrawing(drawing: DrawingEntity): Long

    @Update
    suspend fun updateDrawing(drawing: DrawingEntity)

    @Delete
    suspend fun deleteDrawing(drawing: DrawingEntity)

    @Query("SELECT * FROM collections ORDER BY name ASC")
    fun observeAllCollections(): Flow<List<DrawingCollection>>

    @Query("SELECT COUNT(*) FROM collections")
    suspend fun getCollectionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: DrawingCollection): Long

    @Update
    suspend fun updateCollection(collection: DrawingCollection)

    @Delete
    suspend fun deleteCollection(collection: DrawingCollection)

    @Query("UPDATE drawings SET collectionId = NULL WHERE collectionId = :collectionId")
    suspend fun clearCollectionFromDrawings(collectionId: Long)
}
