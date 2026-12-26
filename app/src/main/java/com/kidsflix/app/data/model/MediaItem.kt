package com.kidsflix.app.data.model

import android.net.Uri

enum class MediaCategoryType(val displayName: String) {
    COLLECTIONS("Coleções"),
    MOVIES("Filmes"),
    SERIES("Séries & Desenhos"),
    OTHER("Outros Vídeos")
}

data class MediaItem(
    val id: Long,
    val title: String,
    val titlePt: String = "",
    val titleEn: String = "",
    val uri: Uri,
    val path: String,
    val duration: Long,
    val size: Long,
    val category: MediaCategoryType,
    val folderName: String,
    val seasonName: String = "",
    val thumbnailUri: Uri? = null,
    val imdbRating: String = "",
    val description: String = "",
    val descriptionPt: String = "",
    val descriptionEn: String = "",
    val isOmdbSynced: Boolean = false
)

// Representa uma Coleção/Franquia de Filmes (ex: Barbie)
data class MovieCollectionItem(
    val title: String,
    val bannerUri: Uri?,
    val movies: List<MediaItem>
)

// Representa uma Série inteira (contendo suas temporadas/episódios)
data class SeriesItem(
    val title: String,
    val bannerUri: Uri?,
    val seasons: Map<String, List<MediaItem>> // "Season 01" -> lista de episódios
)

// Representa o item genérico exibido no Carrossel da Tela Principal
sealed class HomeDisplayItem {
    data class Movie(val item: MediaItem) : HomeDisplayItem()
    data class MovieCollection(val collection: MovieCollectionItem) : HomeDisplayItem()
    data class Series(val series: SeriesItem) : HomeDisplayItem()
    data class Other(val item: MediaItem) : HomeDisplayItem()
}

data class MediaCategory(
    val type: MediaCategoryType,
    val title: String,
    val displayItems: List<HomeDisplayItem>
)
