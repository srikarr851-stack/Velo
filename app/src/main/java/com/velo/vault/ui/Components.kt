package com.velo.vault.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.vault.AppViewModel
import com.velo.vault.data.DocumentCategory
import com.velo.vault.data.DocumentEntity
import com.velo.vault.data.DocumentFormats
import com.velo.vault.data.PageEntity
import com.velo.vault.data.DateAmountParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun VeloCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = MaterialTheme.shapes.large,
        color = VeloSurface,
        border = BorderStroke(1.dp, VeloHairline)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun VeloButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    haptic: VeloHaptic? = null
) {
    val motion = LocalVeloMotion.current
    Surface(
        modifier = modifier.heightIn(min = 48.dp).then(Modifier.clickable(enabled = enabled) {
            if (haptic != null) motion?.haptic(haptic)
            onClick()
        }),
        shape = RoundedCornerShape(14.dp),
        color = if (accent) VeloCyan else VeloSurface,
        border = if (accent) null else BorderStroke(1.dp, VeloHairline),
        contentColor = if (accent) VeloBackground else VeloText
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            leading?.invoke()
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (accent) VeloBackground else VeloText,
                modifier = Modifier.padding(start = if (leading != null) 8.dp else 0.dp)
            )
        }
    }
}

@Composable
fun VeloIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = VeloText
) {
    Surface(
        modifier = modifier.size(48.dp).clickable { onClick() },
        shape = CircleShape,
        color = VeloSurface,
        border = BorderStroke(1.dp, VeloHairline)
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint)
        }
    }
}

@Composable
fun VeloTopBar(onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VeilLogo(sizeDp = 38)
            Text("Veil", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.headlineMedium)
        }
        Surface(
            Modifier.size(48.dp).clickable { onSettings() },
            shape = CircleShape,
            color = VeloSurface,
            border = BorderStroke(1.dp, VeloHairline)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = VeloText)
            }
        }
    }
}

@Composable
fun MonoText(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = VeloText, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontFamily = LocalMonoFont.current,
        fontSize = fontSize,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalMonoFont.current)
    )
}

@Composable
fun VeloTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        enabled = enabled,
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VeloCyan,
            unfocusedBorderColor = VeloHairline,
            focusedTextColor = VeloText,
            unfocusedTextColor = VeloText,
            focusedLabelColor = VeloCyan,
            unfocusedLabelColor = VeloMuted,
            cursorColor = VeloCyan
        ),
        shape = RoundedCornerShape(14.dp)
    )
}

@Composable
fun PageThumbnail(page: PageEntity?, viewModel: AppViewModel, modifier: Modifier = Modifier) {
    var bitmap by remember(page?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page?.id) {
        if (page == null || !DocumentFormats.isImage(page.mimeType)) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = viewModel.readPage(page)
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } finally {
                    bytes.fill(0)
                }
            }.getOrNull()
        }
    }
    Box(
        modifier.clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Document page thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (page != null && !DocumentFormats.isImage(page.mimeType)) {
            Text(
                DocumentFormats.label(page.mimeType),
                color = VeloMuted,
                style = MaterialTheme.typography.labelLarge
            )
        } else {
            VeilLogo(sizeDp = 42)
        }
    }
}

@Composable
fun DocumentCard(
    document: DocumentEntity,
    page: PageEntity?,
    viewModel: AppViewModel,
    onClick: () -> Unit,
    onPin: () -> Unit,
    modifier: Modifier = Modifier
) {
    VeloCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PageThumbnail(page, viewModel, Modifier.size(64.dp, 76.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    document.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    document.category + document.merchant?.let { " · $it" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = VeloMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!document.amount.isNullOrBlank()) {
                        MonoText(DateAmountParser.formatAmount(document.amount), fontSize = 12.sp, color = VeloCyan)
                    } else if (!document.expiryDate.isNullOrBlank()) {
                        MonoText(DateAmountParser.formatDate(document.expiryDate), fontSize = 12.sp, color = VeloViolet)
                    } else {
                        Text("Open document", style = MaterialTheme.typography.labelSmall, color = VeloMuted)
                    }
                }
            }
            IconButton(onClick = onPin, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = if (document.pinned) "Unpin document" else "Pin document",
                    tint = if (document.pinned) VeloCyan else VeloMuted
                )
            }
        }
    }
}

@Composable
fun CategoryFilters(selected: DocumentCategory?, onSelected: (DocumentCategory?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(label = "All", selected = selected == null, onClick = { onSelected(null) })
        }
        items(DocumentCategory.entries) { category ->
            FilterChip(label = category.label, selected = selected == category, onClick = { onSelected(category) })
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        Modifier.heightIn(min = 48.dp).clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = if (selected) VeloCyan else VeloSurface,
        border = BorderStroke(1.dp, if (selected) VeloCyan else VeloHairline)
    ) {
        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) VeloBackground else VeloText, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    searching: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask or search…"
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val settings = LocalVeloSettings.current
    Column(modifier) {
        Surface(
            Modifier.fillMaxWidth().heightIn(min = 58.dp),
            shape = RoundedCornerShape(20.dp),
            color = VeloSurface,
            border = BorderStroke(1.dp, if (focused) VeloCyan else VeloHairline)
        ) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = if (focused) VeloCyan else VeloMuted)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    singleLine = true,
                    interactionSource = interaction,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = VeloText),
                    cursorBrush = SolidColor(VeloCyan),
                    decorationBox = { innerTextField ->
                        Box {
                            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = VeloMuted)
                            innerTextField()
                        }
                    }
                )
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = VeloMuted)
                    }
                }
            }
        }
        if (focused || searching) {
            LiquidEdge(active = focused || searching, intensity = settings.effectsIntensity, reducedMotion = settings.reducedMotion)
        }
    }
}

@Composable
fun ExpandableAdd(onScan: () -> Unit, onImport: () -> Unit, onCamera: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, MotionTokens.gentle, label = "add morph")
    Column(horizontalAlignment = Alignment.End) {
        AnimatedVisibility(visible = expanded) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VeloButton("Scan", onClick = { expanded = false; onScan() }, accent = true)
                VeloButton("Import", onClick = { expanded = false; onImport() })
                VeloButton("System camera", onClick = { expanded = false; onCamera() })
            }
        }
        Surface(
            Modifier.size(56.dp).clickable { expanded = !expanded },
            shape = CircleShape,
            color = VeloCyan,
            contentColor = VeloBackground
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = if (expanded) "Close scan actions" else "Scan or import",
                    tint = VeloBackground,
                    modifier = Modifier.rotate(rotation)
                )
            }
        }
    }
}

@Composable
fun VeloEmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 42.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        VeilLogo(sizeDp = 64)
        Text(title, Modifier.padding(top = 20.dp), style = MaterialTheme.typography.headlineMedium, color = VeloText)
        Text(body, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = VeloMuted)
        action?.invoke()
    }
}

@Composable
fun VeloErrorState(message: String, onRetry: () -> Unit) {
    VeloCard {
        Text("Something interrupted the veil", style = MaterialTheme.typography.titleLarge, color = VeloRose)
        Text(message, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = VeloMuted)
        VeloButton("Try again", onClick = onRetry, modifier = Modifier.padding(top = 16.dp), accent = true)
    }
}

@Composable
fun VeloLoadingState(label: String = "Opening your private vault…") {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = VeloCyan, strokeWidth = 2.dp)
        Text(label, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium, color = VeloMuted)
    }
}
