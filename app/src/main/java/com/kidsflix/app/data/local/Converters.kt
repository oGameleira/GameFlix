package com.kidsflix.app.data.local

import androidx.room.TypeConverter
import com.kidsflix.app.data.model.MediaCategoryType

class Converters {
    @TypeConverter
    fun fromCategoryType(value: MediaCategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): MediaCategoryType = try {
        MediaCategoryType.valueOf(value)
    } catch (e: Exception) {
        MediaCategoryType.OTHER
    }
}
