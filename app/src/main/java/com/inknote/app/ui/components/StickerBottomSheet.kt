package com.inknote.app.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inknote.app.export.CustomStickerStorage
import com.inknote.app.export.RecentStickerItem
import com.inknote.app.export.StickerCollection
import com.inknote.app.model.StickerCategory
import com.inknote.app.model.StickerType
import kotlinx.coroutines.launch
import java.io.File

private sealed class StickerTab {
    data class BuiltIn(val category: StickerCategory) : StickerTab()
    data class UserCollection(val collection: StickerCollection) : StickerTab()
}

/**
 * Zenginleştirilmiş Çıkartma Kütüphanesi alt paneli:
 * - Son Kullanılanlar (kalıcı geçmiş)
 * - Yapışkan Notlar (10 vektörel post-it)
 * - Eğitim, Planlama, Hava Durumu, Sevimli, Doğa, Duygu & Enerji, Yaşam
 * - Özel Çıkartmalarım + kullanıcı tanımlı **+ Yeni Koleksiyon** (Fotoğraflar ve Dosyalardan içe aktarma)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerBottomSheet(
    onSelectSticker: (StickerType) -> Unit,
    onSelectCustomSticker: (filePath: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableStateOf<StickerTab>(StickerTab.BuiltIn(StickerCategory.STICKY_NOTES)) }
    var recentStickers by remember { mutableStateOf<List<RecentStickerItem>>(emptyList()) }
    var defaultCustomStickers by remember { mutableStateOf<List<File>>(emptyList()) }
    var collections by remember { mutableStateOf<List<StickerCollection>>(emptyList()) }
    var collectionStickersMap by remember { mutableStateOf<Map<String, List<File>>>(emptyMap()) }

    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    var pendingDeleteCollection by remember { mutableStateOf<StickerCollection?>(null) }

    suspend fun reloadCustomData() {
        defaultCustomStickers = CustomStickerStorage.loadSavedStickers(context)
        val loadedCollections = CustomStickerStorage.loadCollections(context)
        collections = loadedCollections
        collectionStickersMap = loadedCollections.associate { col ->
            col.id to CustomStickerStorage.loadCollectionStickers(context, col.id)
        }
        recentStickers = CustomStickerStorage.loadRecentStickers(context)
    }

    LaunchedEffect(Unit) {
        reloadCustomData()
    }

    // Aktif koleksiyona göre içe aktarma yardımcısı (Fotoğraflar veya Dosyalar)
    fun handleImportedUri(uri: android.net.Uri?) {
        if (uri == null) return
        val activeCollectionId = (selectedTab as? StickerTab.UserCollection)?.collection?.id
        scope.launch {
            val result = if (activeCollectionId != null) {
                CustomStickerStorage.importStickerToCollection(context, activeCollectionId, uri)
            } else {
                CustomStickerStorage.importCustomSticker(context, uri)
            }
            result.onSuccess { saved ->
                CustomStickerStorage.recordRecentCustom(context, saved.absolutePath)
                reloadCustomData()
                onSelectCustomSticker(saved.absolutePath)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handleImportedUri(uri) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handleImportedUri(uri) }

    fun selectBuiltInSticker(stickerType: StickerType) {
        CustomStickerStorage.recordRecentBuiltIn(context, stickerType)
        recentStickers = CustomStickerStorage.loadRecentStickers(context)
        if (stickerType.isVector) {
            scope.launch {
                val file = StickerVectorRenderer.ensureVectorStickerFile(context, stickerType)
                onSelectCustomSticker(file.absolutePath)
            }
        } else {
            onSelectSticker(stickerType)
        }
    }

    fun selectCustomFile(filePath: String) {
        CustomStickerStorage.recordRecentCustom(context, filePath)
        recentStickers = CustomStickerStorage.loadRecentStickers(context)
        onSelectCustomSticker(filePath)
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
                .padding(bottom = 14.dp)
        ) {
            // Başlık Satırı
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Çıkartmalar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Dokunarak ekle • Yapışkan notlar, eğitim rozetleri ve özel koleksiyonların",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // İçerik Izgarası
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(336.dp)
            ) {
                when (val tab = selectedTab) {
                    is StickerTab.BuiltIn -> when (tab.category) {
                        StickerCategory.RECENT -> {
                            RecentStickersContent(
                                items = recentStickers,
                                onSelectBuiltIn = ::selectBuiltInSticker,
                                onSelectCustom = ::selectCustomFile
                            )
                        }

                        StickerCategory.CUSTOM -> {
                            CustomCollectionContent(
                                title = "Özel Çıkartmalarım",
                                stickers = defaultCustomStickers,
                                showDeleteCollection = false,
                                onImportFromPhotos = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onImportFromFiles = {
                                    filePickerLauncher.launch(arrayOf("image/*"))
                                },
                                onSelectFile = { file -> selectCustomFile(file.absolutePath) },
                                onDeleteFile = { file ->
                                    scope.launch {
                                        CustomStickerStorage.deleteCustomSticker(file)
                                        reloadCustomData()
                                    }
                                },
                                onDeleteCollection = {}
                            )
                        }

                        else -> {
                            val filteredStickers = remember(tab.category) {
                                StickerType.entries.filter { it.category == tab.category }
                            }
                            BuiltInStickerGrid(
                                stickers = filteredStickers,
                                onSelect = ::selectBuiltInSticker
                            )
                        }
                    }

                    is StickerTab.UserCollection -> {
                        val files = collectionStickersMap[tab.collection.id].orEmpty()
                        CustomCollectionContent(
                            title = tab.collection.name,
                            stickers = files,
                            showDeleteCollection = true,
                            onImportFromPhotos = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onImportFromFiles = {
                                filePickerLauncher.launch(arrayOf("image/*"))
                            },
                            onSelectFile = { file -> selectCustomFile(file.absolutePath) },
                            onDeleteFile = { file ->
                                scope.launch {
                                    CustomStickerStorage.deleteCustomSticker(file)
                                    reloadCustomData()
                                }
                            },
                            onDeleteCollection = { pendingDeleteCollection = tab.collection }
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Alt Kategori Çubuğu (Yatay kaydırılabilir hap sekmeler + "+ Yeni Koleksiyon")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(StickerCategory.entries, key = { it.name }) { category ->
                    val isSelected = selectedTab == StickerTab.BuiltIn(category)
                    CategoryPillChip(
                        label = category.label,
                        icon = categoryIcon(category),
                        selected = isSelected,
                        onClick = { selectedTab = StickerTab.BuiltIn(category) }
                    )
                }

                items(collections, key = { "col_${it.id}" }) { col ->
                    val isSelected = (selectedTab as? StickerTab.UserCollection)?.collection?.id == col.id
                    CategoryPillChip(
                        label = col.name,
                        icon = Icons.Rounded.FolderSpecial,
                        selected = isSelected,
                        onClick = { selectedTab = StickerTab.UserCollection(col) }
                    )
                }

                item(key = "add_new_collection") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                newCollectionName = ""
                                showNewCollectionDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Yeni Koleksiyon",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Yeni Koleksiyon",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // "+ Yeni Koleksiyon" Oluşturma İletişim Kutusu
    if (showNewCollectionDialog) {
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("Yeni Çıkartma Koleksiyonu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kendi çıkartmalarını düzenlemek için bir koleksiyon adı belirle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = { if (it.length <= 32) newCollectionName = it },
                        singleLine = true,
                        label = { Text("Koleksiyon Adı") },
                        placeholder = { Text("Örn: Biyoloji, Bullet Journal...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newCollectionName.trim().isNotEmpty(),
                    onClick = {
                        val name = newCollectionName.trim()
                        showNewCollectionDialog = false
                        scope.launch {
                            CustomStickerStorage.createCollection(context, name).onSuccess { created ->
                                reloadCustomData()
                                selectedTab = StickerTab.UserCollection(created)
                            }
                        }
                    }
                ) {
                    Text("Oluştur")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) {
                    Text("İptal")
                }
            }
        )
    }

    // Koleksiyon Silme Onayı
    pendingDeleteCollection?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCollection = null },
            title = { Text("Koleksiyonu Sil") },
            text = {
                Text("\"${target.name}\" koleksiyonu ve içindeki özel çıkartmalar kalıcı olarak silinsin mi?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteCollection = null
                        scope.launch {
                            CustomStickerStorage.deleteCollection(context, target.id)
                            reloadCustomData()
                            if ((selectedTab as? StickerTab.UserCollection)?.collection?.id == target.id) {
                                selectedTab = StickerTab.BuiltIn(StickerCategory.CUSTOM)
                            }
                        }
                    }
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCollection = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun CategoryPillChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun categoryIcon(category: StickerCategory): ImageVector = when (category) {
    StickerCategory.RECENT -> Icons.Rounded.History
    StickerCategory.STICKY_NOTES -> Icons.AutoMirrored.Rounded.StickyNote2
    StickerCategory.STUDY -> Icons.Rounded.School
    StickerCategory.PLANNING -> Icons.AutoMirrored.Rounded.EventNote
    StickerCategory.WEATHER -> Icons.Rounded.WbSunny
    StickerCategory.CUTE -> Icons.Rounded.Favorite
    StickerCategory.NATURE -> Icons.Rounded.Park
    StickerCategory.MOOD -> Icons.Rounded.Bolt
    StickerCategory.LIFESTYLE -> Icons.Rounded.Palette
    StickerCategory.CUSTOM -> Icons.Rounded.Collections
}

@Composable
private fun BuiltInStickerGrid(
    stickers: List<StickerType>,
    onSelect: (StickerType) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 94.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(stickers, key = { it.name }) { stickerType ->
            BuiltInStickerTile(
                stickerType = stickerType,
                onClick = { onSelect(stickerType) }
            )
        }
    }
}

@Composable
private fun BuiltInStickerTile(
    stickerType: StickerType,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val previewImg: ImageBitmap? = remember(stickerType) {
        if (stickerType.isVector) {
            StickerVectorRenderer.renderVectorPreview(stickerType)
        } else {
            StickerAssetCache.loadImageBitmap(context, stickerType.assetFile)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (previewImg != null) {
                Image(
                    bitmap = previewImg,
                    contentDescription = stickerType.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(56.dp)
                )
            } else {
                Spacer(modifier = Modifier.size(56.dp))
            }
            Text(
                text = stickerType.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentStickersContent(
    items: List<RecentStickerItem>,
    onSelectBuiltIn: (StickerType) -> Unit,
    onSelectCustom: (String) -> Unit
) {
    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Henüz son kullanılan çıkartma yok",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Kullandığın yapışkan notlar, eğitim ikonları ve özel çıkartmalar hızlı erişim için burada listelenir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 94.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.stableKey }) { recent ->
            when (recent) {
                is RecentStickerItem.BuiltIn -> {
                    BuiltInStickerTile(
                        stickerType = recent.type,
                        onClick = { onSelectBuiltIn(recent.type) }
                    )
                }

                is RecentStickerItem.Custom -> {
                    val bmp = rememberSampledBitmap(recent.filePath)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(94.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectCustom(recent.filePath) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Son Kullanılan Özel Çıkartma",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomCollectionContent(
    title: String,
    stickers: List<File>,
    showDeleteCollection: Boolean,
    onImportFromPhotos: () -> Unit,
    onImportFromFiles: () -> Unit,
    onSelectFile: (File) -> Unit,
    onDeleteFile: (File) -> Unit,
    onDeleteCollection: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showDeleteCollection) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$title (${stickers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDeleteCollection,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Koleksiyonu Sil",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Fotoğraflardan & Dosyalardan İçe Aktarma Düğmeleri
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onImportFromPhotos,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Fotoğraflar", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onImportFromFiles,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dosyalar (PNG)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (stickers.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Bu koleksiyonda henüz çıkartma yok. Yukarıdaki butonlarla Fotoğraflar veya Dosyalar üzerinden şeffaf PNG / JPG görseller ekleyebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 90.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(stickers, key = { it.absolutePath }) { file ->
                    val bmp = rememberSampledBitmap(file.absolutePath)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(94.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectFile(file) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Özel Çıkartma",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Kütüphaneden Sil (X)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xBB0F172A))
                                    .clickable { onDeleteFile(file) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Çıkartmayı Sil",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberSampledBitmap(filePath: String): ImageBitmap? = remember(filePath) {
    runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, opts)
        var sample = 1
        while ((opts.outWidth / sample) > 320 || (opts.outHeight / sample) > 320) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            filePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )?.asImageBitmap()
    }.getOrNull()
}
