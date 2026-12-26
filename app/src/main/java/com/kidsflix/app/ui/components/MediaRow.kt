package com.kidsflix.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidsflix.app.data.model.HomeDisplayItem
import com.kidsflix.app.data.model.MediaCategory
import com.kidsflix.app.data.model.MediaItem
import com.kidsflix.app.data.model.MovieCollectionItem
import com.kidsflix.app.data.model.SeriesItem
import com.kidsflix.app.utils.LanguageManager

@Composable
fun MediaRow(
    category: MediaCategory,
    onMovieClick: (MediaItem) -> Unit,
    onCollectionClick: (MovieCollectionItem) -> Unit,
    onSeriesClick: (SeriesItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayTitle = remember(category.type, LanguageManager.currentLanguage.value) {
        when (category.type) {
            com.kidsflix.app.data.model.MediaCategoryType.COLLECTIONS -> LanguageManager.getString("category_series_collections")
            com.kidsflix.app.data.model.MediaCategoryType.MOVIES -> LanguageManager.getString("category_movies")
            com.kidsflix.app.data.model.MediaCategoryType.SERIES -> LanguageManager.getString("category_series")
            com.kidsflix.app.data.model.MediaCategoryType.OTHER -> LanguageManager.getString("category_other")
        }
    }

    // Formata o texto para exibir letra por letra de cima para baixo na vertical (com quebra por palavra/espaço)
    val verticalText = remember(displayTitle) {
        displayTitle.split(" ").joinToString("\n\n") { word ->
            word.map { it.uppercaseChar() }.joinToString("\n")
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        // Título Vertical no lado esquerdo da lista
        Box(
            modifier = Modifier
                .width(44.dp)
                .padding(start = 12.dp, end = 8.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Text(
                text = verticalText,
                color = Color(0xFFE040FB), // Lilás Claro Vibrante
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 15.sp
            )
        }

        // Carrossel Horizontal de Cards de Mídia
        LazyRow(
            contentPadding = PaddingValues(end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(category.displayItems) { displayItem ->
                when (displayItem) {
                    is HomeDisplayItem.Movie -> {
                        MediaCard(item = displayItem.item, onClick = { onMovieClick(displayItem.item) })
                    }
                    is HomeDisplayItem.MovieCollection -> {
                        MovieCollectionCard(collection = displayItem.collection, onClick = { onCollectionClick(displayItem.collection) })
                    }
                    is HomeDisplayItem.Series -> {
                        SeriesCard(series = displayItem.series, onClick = { onSeriesClick(displayItem.series) })
                    }
                    is HomeDisplayItem.Other -> {
                        MediaCard(item = displayItem.item, onClick = { onMovieClick(displayItem.item) })
                    }
                }
            }
        }
    }
}
