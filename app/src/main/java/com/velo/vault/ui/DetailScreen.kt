package com.velo.vault.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.vault.AppViewModel
import com.velo.vault.data.DateAmountParser
import com.velo.vault.data.DocumentCategory
import com.velo.vault.data.DocumentFormats
import com.velo.vault.data.PageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DetailScreen(
    viewModel: AppViewModel,
    documentId: String,
    onBack: () -> Unit,
    onRequestNotifications: () -> Unit,
    sharedDocumentModifier: (@Composable (String) -> Modifier)? = null
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(documentId) { viewModel.loadDetail(documentId) }
    val detail = uiState.detail
    when {
        detail != null -> DetailContent(viewModel, detail.document.id, onBack, onRequestNotifications, sharedDocumentModifier)
        uiState.error != null -> VeloErrorState(uiState.error!!, onBack)
        else -> VeloLoadingState("Opening document…")
    }
}

@Composable
private fun DetailContent(
    viewModel: AppViewModel,
    documentId: String,
    onBack: () -> Unit,
    onRequestNotifications: () -> Unit,
    sharedDocumentModifier: (@Composable (String) -> Modifier)? = null
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val detail = uiState.detail ?: return
    val document = detail.document
    var editing by remember(document.id) { mutableStateOf(false) }
    var title by remember(document.id, document.updatedAt) { mutableStateOf(document.title) }
    var merchant by remember(document.id, document.updatedAt) { mutableStateOf(document.merchant.orEmpty()) }
    var amount by remember(document.id, document.updatedAt) { mutableStateOf(document.amount.orEmpty()) }
    var category by remember(document.id) { mutableStateOf(document.category) }
    var purchase by remember(document.id, document.updatedAt) { mutableStateOf(document.purchaseDate?.let(DateAmountParser::formatDate).orEmpty()) }
    var expiry by remember(document.id, document.updatedAt) { mutableStateOf(document.expiryDate?.let(DateAmountParser::formatDate).orEmpty()) }
    var reminder by remember(document.id, document.reminderDate) { mutableStateOf(document.reminderDate?.let(DateAmountParser::formatDate).orEmpty()) }
    var formError by remember(document.id) { mutableStateOf<String?>(null) }
    var selectedPage by remember(document.id) { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = VeloText) }
                    Text(if (editing) "Edit document" else "Document", style = MaterialTheme.typography.headlineMedium)
                }
                Row {
                    IconButton(onClick = { editing = !editing }) {
                        Icon(Icons.Rounded.Edit, contentDescription = if (editing) "Close edit" else "Edit", tint = VeloCyan)
                    }
                    IconButton(onClick = { viewModel.togglePin(document.id) }) {
                        Text(if (document.pinned) "Unpin" else "Pin", color = VeloMuted, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { viewModel.deleteDocument(document.id); onBack() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = VeloRose)
                    }
                }
            }
        }
        item {
            if (detail.pages.isEmpty()) {
                VeloEmptyState("No page preview", "The document text is still available below.")
            } else {
                PageZoom(viewModel, detail.pages.getOrNull(selectedPage.coerceIn(0, detail.pages.lastIndex)))
                if (detail.pages.size > 1) {
                    LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(detail.pages, key = { it.id }) { page ->
                            VeloButton(
                                "Page ${page.pageIndex + 1}",
                                onClick = { selectedPage = page.pageIndex },
                                accent = selectedPage == page.pageIndex
                            )
                        }
                    }
                }
            }
        }
        item {
            if (editing) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VeloTextField(title, { title = it }, "Title")
                    VeloTextField(merchant, { merchant = it }, "Merchant")
                    VeloTextField(amount, { amount = it }, "Amount")
                    VeloTextField(purchase, { purchase = it }, "Purchase date · dd/mm/yyyy")
                    VeloTextField(expiry, { expiry = it }, "Expiry date · dd/mm/yyyy")
                    Text("Category", color = VeloMuted, style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DocumentCategory.entries) { item ->
                            VeloButton(item.label, onClick = { category = item.label }, accent = category == item.label)
                        }
                    }
                    formError?.let { Text(it, color = VeloRose, style = MaterialTheme.typography.bodySmall) }
                    VeloButton(
                        "Save changes",
                        onClick = {
                            val purchaseDate = parseDetailDate(purchase)
                            val expiryDate = parseDetailDate(expiry)
                            val amountValue = parseDetailAmount(amount)
                            formError = when {
                                title.isBlank() -> "Title cannot be blank."
                                purchase.isNotBlank() && purchaseDate == null -> "Invalid purchase date."
                                expiry.isNotBlank() && expiryDate == null -> "Invalid expiry date."
                                amount.isNotBlank() && amountValue == null -> "Invalid amount."
                                else -> null
                            }
                            if (formError == null) {
                                viewModel.editDocument(
                                    document.copy(
                                        title = title.trim(),
                                        merchant = merchant.ifBlank { null },
                                        amount = amountValue?.toPlainString(),
                                        category = category,
                                        purchaseDate = purchaseDate?.toString(),
                                        expiryDate = expiryDate?.toString(),
                                        expiryEstimated = false
                                    )
                                )
                                editing = false
                            }
                        },
                        accent = true,
                        haptic = VeloHaptic.Save
                    )
                }
            } else {
                VeloCard(modifier = sharedDocumentModifier?.invoke("document-${document.id}") ?: Modifier) {
                    Text(document.title, style = MaterialTheme.typography.headlineLarge)
                    Text(document.category + document.merchant?.let { " · $it" }.orEmpty(), color = VeloMuted, style = MaterialTheme.typography.bodyMedium)
                    DetailField("Amount", DateAmountParser.formatAmount(document.amount))
                    DetailField("Purchased", DateAmountParser.formatDate(document.purchaseDate))
                    DetailField("Expires", DateAmountParser.formatDate(document.expiryDate) + if (document.expiryEstimated) " · estimated" else "")
                }
            }
        }
        item {
            VeloCard {
                Text("Reminder", style = MaterialTheme.typography.titleLarge)
                Text("A system notification is requested only when you first set a reminder.", color = VeloMuted, style = MaterialTheme.typography.bodySmall)
                VeloTextField(reminder, { reminder = it }, "Reminder date · dd/mm/yyyy", modifier = Modifier.padding(top = 10.dp))
                VeloButton(
                    "Save reminder",
                    onClick = {
                        val date = parseDetailDate(reminder)
                        if (reminder.isNotBlank() && date == null) formError = "Use dd/mm/yyyy for the reminder."
                        else {
                            formError = null
                            viewModel.setReminder(document.id, date?.toString())
                            if (date != null) onRequestNotifications()
                        }
                    },
                    modifier = Modifier.padding(top = 10.dp)
                )
                formError?.let { Text(it, color = VeloRose, style = MaterialTheme.typography.bodySmall) }
            }
        }
        item {
            VeloCard {
                Text("Full text", style = MaterialTheme.typography.titleLarge)
                if (document.fullText.isBlank()) Text("No text was recognized for this document.", color = VeloMuted, style = MaterialTheme.typography.bodyMedium)
                else SelectionContainer {
                    Text(document.fullText, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = VeloText)
                }
            }
        }
        item {
            VeloButton(
                "Share page",
                onClick = {
                    if (detail.pages.isEmpty()) return@VeloButton
                    val page = detail.pages.getOrNull(selectedPage) ?: return@VeloButton
                    viewModel.externalActivityOpened()
                    scope.launch(Dispatchers.IO) {
                        val file = viewModel.createShareFile(page)
                        try {
                            withContext(Dispatchers.Main) { shareFile(context, file) }
                        } catch (error: Exception) {
                            viewModel.deleteShareFile(file)
                            throw error
                        }
                        Handler(Looper.getMainLooper()).postDelayed({ viewModel.deleteShareFile(file) }, 60_000)
                    }
                },
                accent = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = VeloMuted, style = MaterialTheme.typography.bodySmall)
        MonoText(value, color = VeloText, fontSize = 13.sp)
    }
}

@Composable
private fun PageZoom(viewModel: AppViewModel, page: PageEntity?) {
    if (page == null) return
    var bitmap by remember(page.id) { mutableStateOf<ImageBitmap?>(null) }
    var scale by remember(page.id) { mutableFloatStateOf(1f) }
    var offset by remember(page.id) { mutableStateOf(Offset.Zero) }
    LaunchedEffect(page.id) {
        if (!DocumentFormats.isImage(page.mimeType)) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = viewModel.readPage(page)
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } finally {
                    bytes.fill(0)
                }
            }.getOrNull()
        }
    }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        offset += pan
    }
    Column {
        Box(Modifier.fillMaxWidth().height(360.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
            if (!DocumentFormats.isImage(page.mimeType)) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "${DocumentFormats.label(page.mimeType)} file",
                        style = MaterialTheme.typography.titleLarge,
                        color = VeloText
                    )
                    Text(
                        "The original file is encrypted on this phone. Use Share page to open it.",
                        Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeloMuted
                    )
                }
            } else if (bitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap!!,
                    contentDescription = "Zoomable document page; pinch to zoom",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                        .transformable(state = transform)
                )
            } else {
                VeloLoadingState("Decrypting page…")
            }
        }
        VeloButton("Reset zoom", onClick = { scale = 1f; offset = Offset.Zero }, modifier = Modifier.padding(top = 8.dp))
    }
}

private fun shareFile(context: android.content.Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = DocumentFormats.mimeForFileName(file.name)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share document page"))
}

private fun parseDetailDate(value: String) = if (value.isBlank()) null else DateAmountParser.parseDate(value)
private fun parseDetailAmount(value: String) = if (value.isBlank()) null else DateAmountParser.parseAmount(if (value.contains("₹") || value.contains("Rs", true) || value.contains("INR", true)) value else "₹$value")
