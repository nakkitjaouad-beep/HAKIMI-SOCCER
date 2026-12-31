package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SeasonEntity
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.OutfitFontFamily
import java.io.File

@Composable
fun ClubLogoImage(
    customLogoPath: String?,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hakimi_crest)
    } else {
        null
    }
    val model: Any = remember(customLogoPath) {
        if (!customLogoPath.isNullOrBlank()) {
            val file = File(customLogoPath)
            if (file.exists()) file else R.drawable.img_hakimi_crest
        } else {
            R.drawable.img_hakimi_crest
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(NavyDeep),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = stringResource(R.string.cd_club_logo),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    }
}

/**
 * Persistent top branding bar displaying the Hakimi Soccer logo, French & Arabic association name,
 * and a quick season selector pill.
 */
@Composable
fun BrandHeader(
    activeSeason: SeasonEntity?,
    seasons: List<SeasonEntity>,
    customLogoPath: String?,
    onSelectSeason: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NavyDeep)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                border = BorderStroke(1.5.dp, GoldPrimary),
                color = NavyDeep
            ) {
                ClubLogoImage(
                    customLogoPath = customLogoPath,
                    size = 44.dp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.club_name_fr),
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.club_name_ar),
                    color = GoldBright,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activeSeason != null) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = GoldPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .testTag("season_selector_pill")
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = seasons.isNotEmpty()) { menuExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = activeSeason.label,
                                color = GoldBright,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            if (seasons.size > 1) {
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = "Changer de saison",
                                    tint = GoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        seasons.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Saison ${s.label}",
                                        fontWeight = if (s.id == activeSeason.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSelectSeason(s.id)
                                }
                            )
                        }
                    }
                }
            }
        }
        // Thin signature gold rule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(GoldPrimary)
        )
    }
}
