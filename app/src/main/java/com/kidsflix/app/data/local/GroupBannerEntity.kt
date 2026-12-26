package com.kidsflix.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "group_banners")
data class GroupBannerEntity(
    @PrimaryKey val groupName: String,
    val bannerUriString: String
)
