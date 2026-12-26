package com.kidsflix.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidsflix.app.data.model.MediaItem
import com.kidsflix.app.data.model.SeriesItem
import com.kidsflix.app.ui.components.MediaCard
import com.kidsflix.app.ui.theme.KidsRed

@Composable
fun SeriesDetailScreen(
    series: SeriesItem,
    onEpisodeClick: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sortedSeasons = remember(series.seasons) {
        series.seasons.keys.sortedWith(Comparator { s1, s2 ->
            val num1 = Regex("\\d+").find(s1)?.value?.toIntOrNull() ?: Int.MAX_VALUE
            val num2 = Regex("\\d+").find(s2)?.value?.toIntOrNull() ?: Int.MAX_VALUE
            num1.compareTo(num2)
        })
    }
    var selectedSeason by remember(series) { mutableStateOf(sortedSeasons.firstOrNull() ?: "") }
    val episodes = series.seasons[selectedSeason] ?: emptyList()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141414))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabeçalho da Série
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF7B1FA2)) // Roxo claro
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Text(
                    text = series.title,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Carrossel de Seleção de Temporadas (Seasons)
            if (series.seasons.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    items(sortedSeasons) { seasonName ->
                        val isSelected = seasonName == selectedSeason
                        val displaySeasonName = remember(seasonName, com.kidsflix.app.utils.LanguageManager.currentLanguage.value) {
                            val seasonNumMatch = Regex("\\d+").find(seasonName)?.value ?: ""
                            val seasonPrefix = com.kidsflix.app.utils.LanguageManager.getString("season_label")
                            if (seasonNumMatch.isNotEmpty()) "$seasonPrefix $seasonNumMatch" else seasonName
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) KidsRed else Color.White.copy(alpha = 0.1f))
                                .clickable { selectedSeason = seasonName }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = displaySeasonName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            // Grade (Grid) de Episódios em formato de poster de cinema
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(episodes) { episode ->
                    MediaCard(
                        item = episode,
                        onClick = { onEpisodeClick(episode) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
