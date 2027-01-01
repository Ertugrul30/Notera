package com.inknote.app.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.inknote.app.data.preferences.NotebookCoverPattern
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import java.util.Locale

private val StudioCoverPalette = listOf(
    "#0B57D0", "#1A3A6E", "#0F766E", "#15803D",
    "#B45309", "#B91C1C", "#7C3AED", "#BE185D",
    "#334155", "#1C1B1F"
)

data class NotebookStudioConfig(
    val title: String,
    val coverColorHex: String,
    val coverPattern: NotebookCoverPattern,
    val coverPhotoUri: Uri?,
    val defaultPaperStyle: PaperStyle,
    val defaultPageFormat: PageFormat,
    val allowFingerDrawing: Boolean,
    val lockWithPin: Boolean
)

/**
 * Notera v1.1.0 Canlı Önizlemeli Yeni Defter Stüdyosu:
 * - Sol panelde (veya dar ekranda üstte) gerçek zamanlı 3D defter kapağı + içinden görünen kağıt önizlemesi.
 * - Sağ panelde defterin tüm özellikleri: Ad, Kapak Rengi/Deseni/Fotoğrafı, Varsayılan Kağıt Şablonu,
 *   Sayfa Formatı, Parmakla Çizim ve PIN Kilidi.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebookCreatorStudioDialog(
    initialPaperStyle: PaperStyle = PaperStyle.GRID,
    initialPageFormat: PageFormat = PageFormat.A4_PORTRAIT,
    initialAllowFingerDrawing: Boolean = false,
    onDismiss: () -> Unit,
    onCreate: (NotebookStudioConfig) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf(StudioCoverPalette.first()) }
    var selectedPattern by remember { mutableStateOf(NotebookCoverPattern.SOLID) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPaperStyle by remember { mutableStateOf(initialPaperStyle) }
    var selectedPageFormat by remember { mutableStateOf(initialPageFormat) }
    var allowFingerDrawing by remember { mutableStateOf(initialAllowFingerDrawing) }
    var lockWithPin by remember { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }

    val coverPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    val coverColor = remember(selectedHex) {
        runCatching { Color(android.graphics.Color.parseColor(selectedHex)) }.getOrDefault(Color(0xFF0B57D0))
    }

    val previewPhotoBitmap = remember(pickedPhotoUri) {
        pickedPhotoUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    val rainbowBrush = remember {
        Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 16.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 620.dp

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Başlık Barı
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Yeni Defter Stüdyosu",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tüm defter ayarlarını yap ve canlı önizlemede gör",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // İçerik Alanı: Geniş ekranda 2 sütun, dar ekranda üst-alt
                    val previewCard: @Composable (Modifier) -> Unit = { mod ->
                        LiveNotebookPreviewCard(
                            title = name.ifBlank { "Yeni Defterim" },
                            coverColor = coverColor,
                            pattern = selectedPattern,
                            photoBitmap = previewPhotoBitmap,
                            paperStyle = selectedPaperStyle,
                            pageFormat = selectedPageFormat,
                            isLocked = lockWithPin,
                            allowFinger = allowFingerDrawing,
                            modifier = mod
                        )
                    }

                    val controlsColumn: @Composable (Modifier) -> Unit = { mod ->
                        Column(
                            modifier = mod
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Defter Adı") },
                                placeholder = { Text("Örn: Matematik Ders Notları") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Kapak Rengi
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Kapak Rengi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StudioCoverPalette.forEach { hex ->
                                        val c = Color(android.graphics.Color.parseColor(hex))
                                        val sel = hex.equals(selectedHex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                                .border(
                                                    width = if (sel) 2.5.dp else 1.dp,
                                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = CircleShape
                                                )
                                                .clickable { selectedHex = hex }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .border(2.2.dp, rainbowBrush, CircleShape)
                                            .clickable { showCustomColorPicker = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Özel Renk", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            // Kapak Deseni + Fotoğraf
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Kapak Stili & Fotoğraf", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    NotebookCoverPattern.entries.forEach { pat ->
                                        FilterChip(
                                            selected = selectedPattern == pat,
                                            onClick = { selectedPattern = pat },
                                            label = { Text(pat.label, fontSize = 12.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            coverPhotoLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (pickedPhotoUri != null) "Fotoğrafı Değiştir" else "Kapak Fotoğrafı Seç", fontSize = 12.sp)
                                    }
                                    if (pickedPhotoUri != null) {
                                        TextButton(onClick = { pickedPhotoUri = null }) {
                                            Text("Kaldır", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Varsayılan Kağıt Şablonu
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Varsayılan Kağıt Şablonu", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PaperStyle.PickerStyles.forEach { style ->
                                        FilterChip(
                                            selected = selectedPaperStyle == style,
                                            onClick = { selectedPaperStyle = style },
                                            label = { Text(style.label, fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            // Sayfa Formatı
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Sayfa Boyutu", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PageFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = selectedPageFormat == fmt,
                                            onClick = { selectedPageFormat = fmt },
                                            label = { Text(fmt.label, fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Defter Tercihleri (Parmakla Çizim + PIN Kilidi)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Parmakla Çizime İzin Ver", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            "Kapalıyken sadece aktif kalem (Stylus) çizer",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(checked = allowFingerDrawing, onCheckedChange = { allowFingerDrawing = it })
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("PIN Kilidi ile Koru", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            "Defter açılırken PIN doğrulaması ister",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(checked = lockWithPin, onCheckedChange = { lockWithPin = it })
                            }
                        }
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(460.dp)
                        ) {
                            previewCard(
                                Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(20.dp)
                            )
                            controlsColumn(
                                Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(500.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            previewCard(
                                Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(16.dp)
                            )
                            // Dar ekranda iç scroll yerine doğrudan Column
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text("Defter Adı") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Kapak Rengi", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StudioCoverPalette.forEach { hex ->
                                        val c = Color(android.graphics.Color.parseColor(hex))
                                        val sel = hex.equals(selectedHex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                                .border(if (sel) 2.5.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                                .clickable { selectedHex = hex }
                                        )
                                    }
                                }
                                Text("Kağıt Şablonu", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PaperStyle.PickerStyles.forEach { style ->
                                        FilterChip(
                                            selected = selectedPaperStyle == style,
                                            onClick = { selectedPaperStyle = style },
                                            label = { Text(style.label, fontSize = 12.sp) }
                                        )
                                    }
                                }
                                Text("Sayfa Boyutu", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PageFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = selectedPageFormat == fmt,
                                            onClick = { selectedPageFormat = fmt },
                                            label = { Text(fmt.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Alt Butonlar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Vazgeç") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onCreate(
                                    NotebookStudioConfig(
                                        title = name.trim(),
                                        coverColorHex = selectedHex,
                                        coverPattern = selectedPattern,
                                        coverPhotoUri = pickedPhotoUri,
                                        defaultPaperStyle = selectedPaperStyle,
                                        defaultPageFormat = selectedPageFormat,
                                        allowFingerDrawing = allowFingerDrawing,
                                        lockWithPin = lockWithPin
                                    )
                                )
                            },
                            enabled = name.isNotBlank(),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text("Defteri Oluştur", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showCustomColorPicker) {
        ColorPickerDialog(
            initialColor = coverColor,
            recentCustomColors = emptyList(),
            onConfirm = { picked ->
                val rgb = picked.toArgb() and 0x00FFFFFF
                selectedHex = String.format(Locale.US, "#%06X", rgb)
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false }
        )
    }
}

@Composable
private fun LiveNotebookPreviewCard(
    title: String,
    coverColor: Color,
    pattern: NotebookCoverPattern,
    photoBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    paperStyle: PaperStyle,
    pageFormat: PageFormat,
    isLocked: Boolean,
    allowFinger: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "CANLI ÖNİZLEME",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        // 3D Defter + Yanında Açık Tam İç Kağıt Önizlemesi (12 şablonun tamamı birebir çizilir)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol: 3D Defter Kapağı
            Box(
                modifier = Modifier
                    .width(134.dp)
                    .height(192.dp)
                    .shadow(8.dp, RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 14.dp, bottomEnd = 14.dp))
                    .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 14.dp, bottomEnd = 14.dp))
                    .background(coverColor)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val patColor = Color.White.copy(alpha = 0.18f)
                        when (pattern) {
                            NotebookCoverPattern.DIAGONAL -> {
                                var x = -size.height
                                while (x < size.width + size.height) {
                                    drawLine(patColor, Offset(x, 0f), Offset(x + size.height * 0.6f, size.height), 3.5f)
                                    x += 22f
                                }
                            }
                            NotebookCoverPattern.DOTS, NotebookCoverPattern.STARLIGHT -> {
                                var x = 20f
                                while (x < size.width) {
                                    var y = 20f
                                    while (y < size.height) {
                                        drawCircle(patColor, 3.5f, Offset(x, y))
                                        y += 22f
                                    }
                                    x += 22f
                                }
                            }
                            NotebookCoverPattern.GEOMETRIC, NotebookCoverPattern.MOSAIC -> {
                                var y = 0f
                                while (y < size.height + size.width) {
                                    drawLine(patColor, Offset(0f, y), Offset(size.width, y - size.width * 0.5f), 2.2f)
                                    y += 22f
                                }
                            }
                            NotebookCoverPattern.LINEN, NotebookCoverPattern.WAVES -> {
                                var y = 16f
                                while (y < size.height) {
                                    drawLine(patColor, Offset(0f, y), Offset(size.width, y), 1.8f)
                                    y += 16f
                                }
                            }
                            NotebookCoverPattern.ACADEMIC_BAND -> {
                                drawRect(
                                    color = Color.White.copy(alpha = 0.22f),
                                    topLeft = Offset(0f, size.height * 0.68f),
                                    size = androidx.compose.ui.geometry.Size(size.width, 24f)
                                )
                            }
                            NotebookCoverPattern.MINIMAL_FRAME -> {
                                drawRect(
                                    color = patColor,
                                    topLeft = Offset(20f, 14f),
                                    size = androidx.compose.ui.geometry.Size(size.width - 30f, size.height - 28f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6f)
                                )
                            }
                            NotebookCoverPattern.SOLID -> {}
                        }
                    }
                }

                // Sol Cilt Sırtı
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(13.dp)
                        .background(Color.Black.copy(alpha = 0.22f))
                )

                // Tam Görünür Kapak Başlığı (kesilme/gizlenme olmadan)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(start = 18.dp, end = 8.dp, top = 18.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F1F1F),
                            maxLines = 3
                        )
                        Text(
                            text = pageFormat.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = Color(0xFF5F6368)
                        )
                    }
                }

                if (isLocked) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Kilitli",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Sağ: Seçili Kağıt Şablonunun Net Tam Önizlemesi
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color(0xFFDDE3EA)),
                modifier = Modifier
                    .width(134.dp)
                    .height(192.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lineCol = Color(0xFFCBD5E1)
                        val accentCol = Color(0xFF93C5FD)
                        val step = 11.dp.toPx()
                        when (paperStyle) {
                            PaperStyle.BLANK -> Unit
                            PaperStyle.LINED -> {
                                drawLine(Color(0xFFFCA5A5), Offset(size.width * 0.16f, 0f), Offset(size.width * 0.16f, size.height), 1.2f)
                                var y = step
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 1.1f)
                                    y += step
                                }
                            }
                            PaperStyle.GRID -> {
                                var x = step
                                while (x < size.width) {
                                    drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), 0.9f)
                                    x += step
                                }
                                var y = step
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.9f)
                                    y += step
                                }
                            }
                            PaperStyle.DOTTED -> {
                                var x = step
                                while (x < size.width) {
                                    var y = step
                                    while (y < size.height) {
                                        drawCircle(lineCol, 1.5f, Offset(x, y))
                                        y += step
                                    }
                                    x += step
                                }
                            }
                            PaperStyle.CORNELL -> {
                                drawLine(accentCol, Offset(0f, size.height * 0.16f), Offset(size.width, size.height * 0.16f), 1.5f)
                                drawLine(accentCol, Offset(size.width * 0.30f, size.height * 0.16f), Offset(size.width * 0.30f, size.height * 0.80f), 1.5f)
                                drawLine(accentCol, Offset(0f, size.height * 0.80f), Offset(size.width, size.height * 0.80f), 1.5f)
                                var y = size.height * 0.16f + step
                                while (y < size.height * 0.80f) {
                                    drawLine(lineCol, Offset(size.width * 0.30f, y), Offset(size.width, y), 0.9f)
                                    y += step
                                }
                            }
                            PaperStyle.WEEKLY_PLANNER -> {
                                drawLine(accentCol, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.3f)
                                for (i in 1..3) {
                                    val y = size.height * (i / 4f)
                                    drawLine(accentCol, Offset(0f, y), Offset(size.width, y), 1.3f)
                                }
                            }
                            PaperStyle.MUSIC_STAFF -> {
                                val st = 4.dp.toPx()
                                var g = 16.dp.toPx()
                                while (g + st * 4f < size.height) {
                                    for (s in 0 until 5) {
                                        drawLine(lineCol, Offset(8f, g + s * st), Offset(size.width - 8f, g + s * st), 0.9f)
                                    }
                                    g += st * 9f
                                }
                            }
                            PaperStyle.ISOMETRIC -> {
                                var x = -size.height
                                while (x < size.width + size.height) {
                                    drawLine(lineCol, Offset(x, 0f), Offset(x + size.height * 0.58f, size.height), 0.85f)
                                    drawLine(lineCol, Offset(x, 0f), Offset(x - size.height * 0.58f, size.height), 0.85f)
                                    x += step * 1.2f
                                }
                            }
                            PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES -> {
                                drawLine(accentCol, Offset(0f, size.height * 0.18f), Offset(size.width, size.height * 0.18f), 1.5f)
                                drawLine(accentCol, Offset(size.width * 0.34f, size.height * 0.18f), Offset(size.width * 0.34f, size.height), 1.3f)
                                var y = size.height * 0.18f + step
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.9f)
                                    y += step
                                }
                            }
                            PaperStyle.TWO_COLUMN -> {
                                drawLine(accentCol, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.5f)
                                var y = step
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.9f)
                                    y += step
                                }
                            }
                            PaperStyle.THREE_COLUMN -> {
                                drawLine(accentCol, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.4f)
                                drawLine(accentCol, Offset(size.width * (2f / 3f), 0f), Offset(size.width * (2f / 3f), size.height), 1.4f)
                                var y = step
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.9f)
                                    y += step
                                }
                            }
                            PaperStyle.CORNELL_GRID -> {
                                val hy = size.height * 0.16f
                                val sy = size.height * 0.80f
                                var x = step
                                while (x < size.width) {
                                    drawLine(lineCol, Offset(x, hy), Offset(x, sy), 0.8f)
                                    x += step
                                }
                                var y = hy + step
                                while (y < sy) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.8f)
                                    y += step
                                }
                                drawLine(accentCol, Offset(0f, hy), Offset(size.width, hy), 1.4f)
                                drawLine(accentCol, Offset(0f, sy), Offset(size.width, sy), 1.4f)
                                drawLine(accentCol, Offset(size.width * 0.28f, hy), Offset(size.width * 0.28f, sy), 1.4f)
                            }
                            PaperStyle.ENGINEERING_GRID -> {
                                val fine = (step * 0.5f).coerceAtLeast(5f)
                                var x = fine; var i = 1
                                while (x < size.width) {
                                    drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), if (i % 4 == 0) 1.4f else 0.6f)
                                    x += fine; i++
                                }
                                var y = fine; var j = 1
                                while (y < size.height) {
                                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), if (j % 4 == 0) 1.4f else 0.6f)
                                    y += fine; j++
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xE6FFFFFF),
                        border = BorderStroke(0.8.dp, Color(0xFFDDE3EA)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = paperStyle.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1F1F1F),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Özet Rozetler
        Text(
            text = buildString {
                append(paperStyle.label)
                append("  •  ")
                append(if (allowFinger) "Parmak + Kalem" else "Sadece Kalem")
                if (isLocked) append("  •  PIN Kilitli")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
