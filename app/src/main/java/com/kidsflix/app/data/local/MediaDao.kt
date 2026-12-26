package com.kidsflix.app.data.local

import androidx.room.*

@Dao
interface MediaDao {

    @Query("SELECT * FROM media_items")
    suspend fun getAllMediaItems(): List<MediaItemEntity>

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun getMediaCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE id NOT IN (:validIds)")
    suspend fun deleteOldItems(validIds: List<Long>)

    @Query("SELECT * FROM group_banners")
    suspend fun getAllGroupBanners(): List<GroupBannerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupBanner(banner: GroupBannerEntity)

    @Query("DELETE FROM group_banners")
    suspend fun clearGroupBanners()

    @Query("DELETE FROM media_items")
    suspend fun clearAll()
}
