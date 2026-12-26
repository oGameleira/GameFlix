package com.kidsflix.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import com.kidsflix.app.data.model.SeriesItem

@Composable
fun SeriesCard(
    series: SeriesItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Formato Vertical de Poster (165dp x 245dp)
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
                .background(Color(0xFF2B2B2B))
                .border(1.5.dp, Color(0xFFE50914).copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (series.bannerUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(series.bannerUri)
                        .decoderFactory(VideoFrameDecoder.Factory())
                        .setParameter(VideoFrameDecoder.VIDEO_FRAME_MICROS_KEY, 2000000L)
                        .crossfade(true)
                        .build(),
                    contentDescription = series.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Ícone visual em destaque se não houver banner extraído
            if (series.bannerUri == null) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(72.dp)
                )
            }

            // Mini ícone discreto de Série no canto superior direito
            Box(
                modifier = Modifier
                    .padding(8.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = "Série",
                    tint = Color(0xFFE50914),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = series.title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp
        )
        
        val isPt = com.kidsflix.app.utils.LanguageManager.currentLanguage.value == com.kidsflix.app.utils.AppLanguage.PORTUGUESE
        Text(
            text = "${series.seasons.size} ${if (isPt) "Temporada(s)" else "Season(s)"}",
            color = Color.Gray,
            fontSize = 14.sp
        )
    }
}
