package org.carlessos.erpiotta.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.carlessos.erpiotta.data.KidFilter
import org.carlessos.erpiotta.data.KidLogEntry
import org.carlessos.erpiotta.data.PhotoAlbumItem
import org.carlessos.erpiotta.data.PreviewFixtures
import org.carlessos.erpiotta.ui.theme.ErPiottaTheme
import org.carlessos.erpiotta.ui.theme.PiotaColors

private val AppleCountRed = Color(0xFFFF3B30)

private fun formatAlbumDateIt(iso: String): String {
    if (iso.length < 10) return iso
    val mons = listOf("Gen", "Feb", "Mar", "Apr", "Mag", "Giu", "Lug", "Ago", "Set", "Ott", "Nov", "Dic")
    return try {
        val d = java.time.LocalDate.parse(iso.take(10))
        "${d.dayOfMonth} ${mons[d.monthValue - 1]} ${d.year}"
    } catch (_: Exception) {
        iso
    }
}

@Composable
fun PhotosAndLogsScreen(
    photos: List<PhotoAlbumItem>,
    logs: List<KidLogEntry>,
    onOpenUrl: (String) -> Unit,
    onAddNewLog: () -> Unit,
) {
    // 0 = Album Foto (DEFAULT!), 1 = Log Bimbi
    var subTab by remember { mutableIntStateOf(0) }
    // 0 = Mosaico (DEFAULT!), 1 = Lista
    var layoutMode by remember { mutableIntStateOf(0) }
    var kidFilter by remember { mutableStateOf(KidFilter.ALL) }

    val filteredPhotos = remember(photos, kidFilter) {
        photos.filter { a ->
            when (kidFilter) {
                KidFilter.ALL -> true
                KidFilter.ALE -> a.kidCode == "Ale" || a.kidCode == "A+S"
                KidFilter.SEB -> a.kidCode == "Seb" || a.kidCode == "A+S"
            }
        }
    }
    val totalPhotosCount = remember(filteredPhotos) { filteredPhotos.sumOf { it.photoCount } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top Sub-tab switch: Album Foto | Log Bimbi
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PiotaColors.SurfaceMuted,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PiotaColors.Border),
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("🖼️ Album Foto (${photos.size})", "📝 Log Bimbi (${logs.size})").forEachIndexed { idx, label ->
                        val sel = subTab == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) Color.White else Color.Transparent)
                                .clickable { subTab = idx }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) PiotaColors.Ink else PiotaColors.Muted,
                            )
                        }
                    }
                }
            }
        }

        if (subTab == 0) {
            // Google Photos style header + stats pill
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Album Foto",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PiotaColors.Ink,
                    )
                    Surface(
                        color = Color(0xFFEDE9FE),
                        shape = RoundedCornerShape(99.dp),
                    ) {
                        Text(
                            text = "${filteredPhotos.size} album" + if (totalPhotosCount > 0) " · $totalPhotosCount+ foto" else "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C3AED),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Kid filter pills + ⊞ Mosaico | ☰ Lista segmented toggle
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(
                        KidFilter.ALL to "Tutti",
                        KidFilter.ALE to "Ale",
                        KidFilter.SEB to "Seby",
                    ).forEach { (kf, lbl) ->
                        val active = kidFilter == kf
                        val bg = when {
                            active -> PiotaColors.Ink
                            kf == KidFilter.ALE -> PiotaColors.AleBg
                            kf == KidFilter.SEB -> PiotaColors.SebBg
                            else -> Color.White
                        }
                        val fg = when {
                            active -> Color.White
                            kf == KidFilter.ALE -> PiotaColors.AleInk
                            kf == KidFilter.SEB -> PiotaColors.SebInk
                            else -> PiotaColors.Muted
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, if (active) PiotaColors.Ink else PiotaColors.Border),
                            modifier = Modifier.clickable { kidFilter = kf },
                        ) {
                            Text(
                                text = lbl,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Surface(
                        color = Color(0xFFE2E8F0),
                        shape = RoundedCornerShape(9.dp),
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            listOf("⊞ Mosaico", "☰ Lista").forEachIndexed { idx, lbl ->
                                val on = layoutMode == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (on) Color.White else Color.Transparent)
                                        .clickable { layoutMode = idx }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (on) PiotaColors.Ink else PiotaColors.Muted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredPhotos.isEmpty()) {
                item {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PiotaColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Nessun album trovato per questo filtro.",
                            fontSize = 13.sp,
                            color = PiotaColors.Muted,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else if (layoutMode == 0) {
                // === MOSAIC 2-COLUMN GRID (DEFAULT) ===
                val rows = filteredPhotos.chunked(2)
                items(rows) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        pair.forEach { album ->
                            PhotoMosaicCard(
                                album = album,
                                onClick = { onOpenUrl(album.url) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // === COMPACT EDITORIAL LIST VIEW ===
                items(filteredPhotos, key = { it.url }) { album ->
                    PhotoListRow(album = album, onClick = { onOpenUrl(album.url) })
                }
            }
        } else {
            // === LOG BIMBI SUB-TAB ===
            item {
                Surface(
                    color = PiotaColors.AleBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PiotaColors.AleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddNewLog),
                ) {
                    Text(
                        text = "+ Aggiungi un nuovo log o traguardo (Piano, Math, FR, DE, Vita...)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PiotaColors.AleInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            items(logs, key = { it.id }) { entry ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PiotaColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            KidChip(if (entry.kid.startsWith("Seb")) "Seb" else if (entry.kid == "A+S") "A+S" else "Ale")
                            Surface(
                                color = PiotaColors.SurfaceMuted,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, PiotaColors.Border),
                            ) {
                                Text(
                                    text = if (entry.subtopic.isNotBlank()) "${entry.topic} · ${entry.subtopic}" else entry.topic,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PiotaColors.Ink,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            if (entry.score.isNotBlank()) {
                                Surface(
                                    color = PiotaColors.SebBg,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = entry.score,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PiotaColors.SebInk,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = entry.timestamp.take(10),
                                fontSize = 11.sp,
                                color = PiotaColors.Muted,
                            )
                        }
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PiotaColors.Ink,
                        )
                        Text(
                            text = "Autore: ${entry.author}" + if (entry.septoberLink.isNotBlank()) " · Septober sync ✓" else "",
                            fontSize = 11.sp,
                            color = PiotaColors.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoMosaicCard(
    album: PhotoAlbumItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kidBg = when (album.kidCode) {
        "Ale" -> Color(0xFF2563EB)
        "Seb" -> Color(0xFF059669)
        else -> Color(0xFF7C3AED)
    }
    val kidLbl = when (album.kidCode) {
        "Ale" -> "Ale P3"
        "Seb" -> "Seby P1"
        else -> "Ale & Seby"
    }
    val isDrive = album.provider.contains("Drive", ignoreCase = true)

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PiotaColors.Border),
        shadowElevation = 1.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .background(
                        Brush.linearGradient(
                            if (isDrive) listOf(Color(0xFFDBEAFE), Color(0xFFE0E7FF))
                            else listOf(Color(0xFF1E293B), Color(0xFF334155))
                        )
                    ),
            ) {
                if (album.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = album.coverUrl,
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (isDrive) Icons.Outlined.Folder else Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = if (isDrive) Color(0xFF2563EB) else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(40.dp)
                            .align(Alignment.Center),
                    )
                }

                // Top-left kid pill
                Surface(
                    color = kidBg,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                ) {
                    Text(
                        text = kidLbl,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }

                // Top-right provider badge
                Surface(
                    color = Color(0xA60F172A),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp),
                ) {
                    Text(
                        text = if (isDrive) "Drive ↗" else "G Photos ↗",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                // Bottom-right Apple-style red photo count pill badge
                AppleCountBadge(
                    count = album.photoCount,
                    isDrive = isDrive,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp),
                )
            }

            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = album.title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PiotaColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "👩‍🏫 ${album.teacher}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatAlbumDateIt(album.dateIso),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PiotaColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun PhotoListRow(
    album: PhotoAlbumItem,
    onClick: () -> Unit,
) {
    val isDrive = album.provider.contains("Drive", ignoreCase = true)
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PiotaColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.padding(9.dp),
        ) {
            Box(modifier = Modifier.size(68.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isDrive) Color(0xFFEFF6FF) else Color(0xFF1E293B)),
                ) {
                    if (album.coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = album.coverUrl,
                            contentDescription = album.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = if (isDrive) Icons.Outlined.Folder else Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = if (isDrive) Color(0xFF2563EB) else Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.Center),
                        )
                    }
                }
                AppleCountBadge(
                    count = album.photoCount,
                    isDrive = isDrive,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = album.title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PiotaColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "👩‍🏫 ${album.teacher} · ${formatAlbumDateIt(album.dateIso)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KidChip(album.kidCode, showAvatar = false)
                    Surface(
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(5.dp),
                    ) {
                        Text(
                            text = album.provider,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Surface(
                color = Color(0xFFF1F5F9),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Apri album",
                        tint = PiotaColors.Ink,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleCountBadge(
    count: Int,
    isDrive: Boolean,
    modifier: Modifier = Modifier,
) {
    val label = when {
        count > 0 -> count.toString()
        isDrive -> "∞"
        else -> "📷"
    }
    val bg = if (isDrive && count == 0) Color(0xFF2563EB) else AppleCountRed
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .border(2.dp, Color.White, RoundedCornerShape(99.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
fun PhotosAndLogsPreview() {
    ErPiottaTheme {
        Surface(color = PiotaColors.Canvas) {
            PhotosAndLogsScreen(
                photos = listOf(
                    PhotoAlbumItem(
                        url = "https://photos.app.goo.gl/DQzkTiNsJtEybgpb8",
                        provider = "Google Photos",
                        kidCode = "Seb",
                        teacher = "Gaby Rayment",
                        activity = "Sport",
                        title = "PR1 - Sports 13.11.26",
                        dateIso = "2026-11-13",
                        photoCount = 23,
                    ),
                    PhotoAlbumItem(
                        url = "https://photos.app.goo.gl/7yvyXDWEv7wJeFC3A",
                        provider = "Google Photos",
                        kidCode = "Ale",
                        teacher = "Christina Schmid",
                        activity = "Arte",
                        title = "P3- Textiles with Lucy Sparrow",
                        dateIso = "2026-12-17",
                        photoCount = 82,
                    ),
                ),
                logs = PreviewFixtures.sampleLogs,
                onOpenUrl = {},
                onAddNewLog = {},
            )
        }
    }
}
