package com.sakib.mymoviehouse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.PillShape

/** Reusable 2:3 VisionOS Liquid Glass poster card for rows and grids. */
@Composable
fun PosterGlassCard(
    meta: Meta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = 132.dp,
) {
    val context = LocalContext.current
    val colModifier = if (cardWidth != null) {
        modifier.width(cardWidth).clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth().clickable(onClick = onClick)
    }

    Column(
        modifier = colModifier,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        GlassCard(
            modifier = if (cardWidth != null) {
                Modifier.width(cardWidth).height(194.dp)
            } else {
                Modifier.fillMaxWidth().aspectRatio(0.67f)
            },
            shape = RoundedCornerShape(20.dp),
            contentPadding = 0.dp,
            borderColor = GlassColors.GlassBorder,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val img = meta.poster?.takeIf { it.isNotBlank() } ?: meta.backdrop
                if (!img.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(img)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(true)
                            .build(),
                        contentDescription = meta.displayTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = GlassColors.TextTertiary,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                // Type Pill (Series / Movie)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(PillShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (meta.type == "series" || meta.type == "tv") "TV" else "FILM",
                        color = GlassColors.AccentCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                // Rating Pill
                val rating = meta.displayRating
                if (!rating.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(PillShape)
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = GlassColors.Gold,
                                modifier = Modifier.size(10.dp),
                            )
                            Text(
                                text = rating,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = meta.displayTitle,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = meta.character?.takeIf { it.isNotBlank() } ?: meta.displayYear
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    color = GlassColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
