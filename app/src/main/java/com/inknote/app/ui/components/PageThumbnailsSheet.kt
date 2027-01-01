package com.inknote.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperTheme
import java.io.File

/**
 * Çoklu sayfa küçük resimleri (Thumbnails) yönetim çekmecesi:
 * Sayfalar arası hızlı geçiş, yeniden sıralama, kopyalama, silme ve yeni sayfa ekleme.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageThumbnailsSheet(
    pageCount: Int,
    pageFormat: PageFormat,
    paperTheme: PaperTheme,
    backgroundImages: List<PageBackgroundImage>,
    bookmarkedPages: Set<Int> = emptySet(),
    onToggleBookmark: (Int) -> Unit = {},
    onJumpToPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onSwapPages: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bgMap = remember(backgroundImages) { backgroundImages.associateBy { it.pageIndex } }
    var showBookmarksOnly by remember { mutableStateOf(false) }
    val visibleIndices = remember(pageCount, bookmarkedPages, showBookmarksOnly) {
        val all = (0 until pageCount).toList()
        if (showBookmarksOnly) all.filter { it in bookmarkedPages } else all
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewCarousel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Sayfalar ($pageCount)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (pageFormat.isBounded) {
                    FilledTonalButton(onClick = onAddPage) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Yeni Sayfa")
                    }
                }
            }

            if (!pageFormat.isBounded) {
                Text(
                    text = "Sınırsız tuval modundasınız. Çoklu sayfa yönetimi için Sayfa Ayarları'ndan A4 veya 16:9 formatını seçebilirsiniz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Tümü / Yer İmleri filtresi
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showBookmarksOnly,
                        onClick = { showBookmarksOnly = false },
                        label = { Text("Tümü ($pageCount)") }
                    )
                    FilterChip(
                        selected = showBookmarksOnly,
                        onClick = { showBookmarksOnly = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Yer İmleri (${bookmarkedPages.count { it < pageCount }})") }
                    )
                }

                if (visibleIndices.isEmpty()) {
                    Text(
                        text = "Henüz yer imi eklenmiş sayfa yok. Herhangi bir sayfanın sağındaki yer imi simgesine dokunabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(visibleIndices.size) { listPos ->
                            val pageIdx = visibleIndices[listPos]
                            val isBookmarked = pageIdx in bookmarkedPages
                            val bgPath = bgMap[pageIdx]?.imagePath
                        val thumbBitmap = remember(bgPath) {
                            if (bgPath != null && File(bgPath).exists()) {
                                runCatching { BitmapFactory.decodeFile(bgPath)?.asImageBitmap() }.getOrNull()
                            } else null
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onJumpToPage(pageIdx) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(58.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(paperTheme.backgroundColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (thumbBitmap != null) {
                                            Image(
                                                bitmap = thumbBitmap,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "${pageIdx + 1}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (paperTheme.isDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = "Sayfa ${pageIdx + 1}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = pageFormat.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleBookmark(pageIdx) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = if (isBookmarked) "Yer İmini Kaldır" else "Yer İmi Ekle",
                                            tint = if (isBookmarked) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSwapPages(pageIdx, pageIdx - 1) },
                                        enabled = pageIdx > 0,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Yukarı Taşı", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onSwapPages(pageIdx, pageIdx + 1) },
                                        enabled = pageIdx < pageCount - 1,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Aşağı Taşı", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDuplicatePage(pageIdx) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Sayfayı Kopyala", modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeletePage(pageIdx) },
                                        enabled = pageCount > 1,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Sayfayı Sil",
                                            tint = if (pageCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
