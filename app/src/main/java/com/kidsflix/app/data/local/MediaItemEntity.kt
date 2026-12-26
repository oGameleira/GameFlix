package com.kidsflix.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kidsflix.app.data.model.MediaCategoryType

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val titlePt: String = "",
    val titleEn: String = "",
    val uriString: String,
    val path: String,
    val duration: Long,
    val size: Long,
    val category: MediaCategoryType,
    val folderName: String,
    val seasonName: String,
    val thumbnailUriString: String,
    val imdbRating: String = "",
    val description: String = "",
    val descriptionPt: String = "",
    val descriptionEn: String = "",
    val isOmdbSynced: Boolean = false,
    val playbackPosition: Long = 0L,
    val lastWatchedTimestamp: Long = 0L
)
