package com.kidsflix.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidsflix.app.data.model.HomeDisplayItem
import com.kidsflix.app.data.model.MediaCategory
import com.kidsflix.app.data.model.MediaItem
import com.kidsflix.app.data.model.MovieCollectionItem
import com.kidsflix.app.data.model.SeriesItem
import com.kidsflix.app.ui.components.MediaRow
import com.kidsflix.app.ui.theme.KidsRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    categories: List<MediaCategory>,
    isLoading: Boolean,
    scanProgress: String = "",
    onMovieClick: (MediaItem) -> Unit,
    onCollectionClick: (MovieCollectionItem) -> Unit,
    onSeriesClick: (SeriesItem) -> Unit,
    onSettingsClick: () -> Unit,
    onStartScan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    // Filtra e ordena dinamicamente as mídias com base na linguagem selecionada e na busca
    val filteredCategories = remember(categories, searchQuery, com.kidsflix.app.utils.LanguageManager.currentLanguage.value) {
        val baseCategories = if (searchQuery.isBlank()) {
            categories
        } else {
            val query = searchQuery.trim().lowercase()
            categories.mapNotNull { category ->
                val filteredItems = category.displayItems.filter { item ->
                    when (item) {
                        is HomeDisplayItem.Movie -> item.item.title.lowercase().contains(query)
                        is HomeDisplayItem.MovieCollection -> item.collection.title.lowercase().contains(query) || item.collection.movies.any { it.title.lowercase().contains(query) }
                        is HomeDisplayItem.Series -> item.series.title.lowercase().contains(query)
                        is HomeDisplayItem.Other -> item.item.title.lowercase().contains(query)
                    }
                }
                if (filteredItems.isNotEmpty()) {
                    category.copy(displayItems = filteredItems)
                } else null
            }
        }

        // Garante que dentro de cada categoria os itens estejam perfeitamente ordenados A-Z na língua atual
        baseCategories.map { category ->
            val sortedItems = category.displayItems.sortedBy { item ->
                when (item) {
                    is HomeDisplayItem.Movie -> item.item.title.lowercase()
                    is HomeDisplayItem.MovieCollection -> item.collection.title.lowercase()
                    is HomeDisplayItem.Series -> item.series.title.lowercase()
                    is HomeDisplayItem.Other -> item.item.title.lowercase()
                }
            }
            category.copy(displayItems = sortedItems)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141414))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabeçalho / Logo GameFlix + Barra de Pesquisa
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "GAME",
                        color = KidsRed,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "FLIX",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Indicador Visual de Escaneamento no Topo
                    if (isLoading) {
                        Surface(
                            color = Color(0xFF7B1FA2).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFFE040FB),
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${com.kidsflix.app.utils.LanguageManager.getString("scanning_in_progress")}${if (scanProgress.isNotEmpty()) " $scanProgress" else ""}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Campo de Busca Elegante e Grande para Tablet
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(com.kidsflix.app.utils.LanguageManager.getString("search_placeholder"), color = Color.Gray, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar",
                                tint = Color.White
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpar",
                                        tint = Color.White
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF7B1FA2),
                            unfocusedContainerColor = Color(0xFF6A1B9A),
                            focusedBorderColor = Color(0xFFAB47BC),
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .width(320.dp)
                            .height(50.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Botão de Configurações
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7B1FA2))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurações",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            if (isLoading && filteredCategories.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = Color(0xFFE040FB),
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = com.kidsflix.app.utils.LanguageManager.getString("scanning_in_progress"),
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (scanProgress.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = scanProgress,
                                color = Color(0xFFE040FB),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (filteredCategories.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = com.kidsflix.app.utils.LanguageManager.getString("no_videos_found"),
                            color = Color.LightGray,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (com.kidsflix.app.utils.LanguageManager.currentLanguage.value.code == "pt") 
                                "Nenhum vídeo foi encontrado no banco de dados. Deseja buscar mídias no dispositivo?" 
                                else "No videos found in database. Would you like to scan device storage?",
                            color = Color.Gray,
                            fontSize = 15.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { onStartScan?.invoke() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B1FA2)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = com.kidsflix.app.utils.LanguageManager.getString("start_manual_scan"),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredCategories) { category ->
                        MediaRow(
                            category = category,
                            onMovieClick = onMovieClick,
                            onCollectionClick = onCollectionClick,
                            onSeriesClick = onSeriesClick
                        )
                    }
                }
            }
        }
    }
}
