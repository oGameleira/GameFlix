package com.kidsflix.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.decode.VideoFrameDecoder
import com.kidsflix.app.data.model.MediaItem

@Composable
fun MediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    
    // Otimizado para telas de tablet como Galaxy Tab S6 Lite
    // Formato Vertical de Capa/Poster de Cinema (Proporção ~ 2:3)
    Column(
        modifier = modifier
            .width(165.dp)
            .padding(6.dp)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .height(245.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.DarkGray)
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.thumbnailUri)
                    .decoderFactory(VideoFrameDecoder.Factory())
                    .setParameter(VideoFrameDecoder.VIDEO_FRAME_MICROS_KEY, 2000000L)
                    .crossfade(enable = true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Ícone de Play centralizado
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Reproduzir",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            // Selo de Avaliação do IMDb no canto superior esquerdo (se disponível)
            if (item.imdbRating.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "★ ${item.imdbRating}",
                        color = Color(0xFFFFC107), // Amarelo Dourado
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Ícone de Informações Técnicas do Arquivo no canto superior direito (controlado pelas Configurações)
            val prefs = remember { context.getSharedPreferences("gameflix_prefs", android.content.Context.MODE_PRIVATE) }
            val showFileInfo = remember { prefs.getBoolean("show_file_info", true) }
            var showInfoDialog by remember { mutableStateOf(false) }

            if (showFileInfo) {
                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopEnd)
                        .size(32.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.Black.copy(alpha = 0.75f))
                        .clickable { showInfoDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "i",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        style = androidx.compose.ui.text.TextStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                    )
                }
            }

            // Pop-up Modal de Informações Detalhadas do Arquivo e IMDb
            if (showInfoDialog) {
                AlertDialog(
                    onDismissRequest = { showInfoDialog = false },
                    title = {
                        Text(
                            text = item.title,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 20.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (item.imdbRating.isNotEmpty()) {
                                Text(
                                    text = "★ Rating IMDb/TMDB: ${item.imdbRating} / 10",
                                    color = Color(0xFFFFC107),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }

                            if (item.description.isNotEmpty()) {
                                Text(
                                    text = "${com.kidsflix.app.utils.LanguageManager.getString("synopsis_label")}: ${item.description}",
                                    color = Color.LightGray,
                                    fontSize = 14.sp
                                )
                            }

                            HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

                            Text(
                                text = "📁 ${com.kidsflix.app.utils.LanguageManager.getString("full_file_path_label")}:",
                                color = Color(0xFFE040FB),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = item.path.ifEmpty { item.uri.toString() },
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )

                            if (item.duration > 0) {
                                val minutes = (item.duration / 1000) / 60
                                Text(
                                    text = "⏱ ${com.kidsflix.app.utils.LanguageManager.getString("duration_label")}: $minutes min",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { showInfoDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B1FA2))
                        ) {
                            Text("Fechar", color = Color.White)
                        }
                    },
                    containerColor = Color(0xFF252525),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp
        )
    }
}
