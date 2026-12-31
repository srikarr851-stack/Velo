package com.velo.vault.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.vault.AppViewModel
import com.velo.vault.CaptureDraft
import com.velo.vault.data.DateAmountParser
import com.velo.vault.data.DocumentCategory

@Composable
fun CaptureReviewScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val draft = uiState.capture
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.cancelCapture(); onBack() }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Cancel capture", tint = VeloText)
            }
            Text("Capture review", style = MaterialTheme.typography.headlineMedium)
        }
        if (uiState.captureLoading && draft == null) {
            CaptureLoading(uiState.captureProgress, uiState.captureError)
        } else if (draft == null && uiState.captureError != null) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "Import couldn't be completed",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeloRose
                )
                Text(
                    uiState.captureError.orEmpty(),
                    Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VeloText
                )
                VeloButton(
                    "Back to Home",
                    onClick = { viewModel.cancelCapture(); onBack() },
                    modifier = Modifier.padding(top = 22.dp),
                    accent = true
                )
            }
        } else if (draft == null) {
            VeloEmptyState(
                "No capture to review",
                "Choose Scan, Import, or System camera from the Home (+) menu."
            )
        } else {
            CaptureForm(viewModel, draft, uiState.captureError, onBack)
        }
    }
}

@Composable
private fun CaptureLoading(progress: Float, error: String?) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Reading your pages", style = MaterialTheme.typography.headlineLarge)
        Text(
            "OCR and encryption run on this device. Detected lines appear as soon as they are recognized.",
            Modifier.padding(top = 10.dp),
            color = VeloMuted,
            style = MaterialTheme.typography.bodyMedium
        )
        Box(
            Modifier.fillMaxWidth().padding(top = 28.dp).height(4.dp)
                .background(VeloHairline)
        ) {
            Box(
                Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp)
                    .background(VeloCyan)
            )
        }
        Text("${(progress * 100).toInt()}% of pages processed", Modifier.padding(top = 12.dp), color = VeloCyan, style = MaterialTheme.typography.labelMedium)
        LiquidEdge(active = true, intensity = 1f, reducedMotion = false)
        error?.let { Text(it, Modifier.padding(top = 18.dp), color = VeloRose) }
    }
}

@Composable
private fun CaptureForm(
    viewModel: AppViewModel,
    draft: CaptureDraft,
    error: String?,
    onBack: () -> Unit
) {
    var title by remember(draft.id) { mutableStateOf(draft.title) }
    var merchant by remember(draft.id) { mutableStateOf(draft.merchant.orEmpty()) }
    var amount by remember(draft.id) { mutableStateOf(draft.amount.orEmpty()) }
    var purchase by remember(draft.id) { mutableStateOf(draft.purchaseDate?.let(DateAmountParser::formatDate).orEmpty()) }
    var expiry by remember(draft.id) { mutableStateOf(draft.expiryDate?.let(DateAmountParser::formatDate).orEmpty()) }
    var expiryEdited by remember(draft.id) { mutableStateOf(false) }
    var formError by remember(draft.id) { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Review what Velo read. Blank means not stated; no value is invented.", color = VeloMuted, style = MaterialTheme.typography.bodyMedium)
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(draft.pages, key = { it.id }) { page ->
                    PageThumbnail(page, viewModel, Modifier.size(92.dp, 112.dp))
                }
            }
        }
        item { VeloTextField(title, { title = it }, "Title *") }
        item {
            Text("Category", style = MaterialTheme.typography.labelLarge, color = VeloMuted)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DocumentCategory.entries.forEach { category ->
                    val selected = draft.category == category.label
                    VeloButton(
                        category.label,
                        onClick = { viewModel.updateCapture { it.copy(category = category.label) } },
                        modifier = Modifier.weight(1f),
                        accent = selected
                    )
                }
            }
        }
        item { VeloTextField(merchant, { merchant = it }, "Merchant (if stated)") }
        item { VeloTextField(amount, { amount = it }, "Amount (₹ or plain number)") }
        item { VeloTextField(purchase, { purchase = it }, "Purchase date · dd/mm/yyyy") }
        item {
            VeloTextField(expiry, { expiry = it; expiryEdited = true }, "Expiry date · dd/mm/yyyy")
            if (draft.expiryEstimated && !expiryEdited) {
                Text("Calculated from the stated warranty duration · estimated", color = VeloViolet, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (draft.warning != null) {
            item { Text(draft.warning, color = VeloRose, style = MaterialTheme.typography.bodySmall) }
        }
        (error ?: formError)?.let { item { Text(it, color = VeloRose, style = MaterialTheme.typography.bodyMedium) } }
        item {
            Text("Recognized text", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
            if (draft.recognizedLines.isEmpty()) {
                Text("No text was recognized. You can still save the file and add a title.", color = VeloMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                draft.recognizedLines.forEach { line ->
                    MatchHighlight(line, Modifier.padding(top = 8.dp).fillMaxWidth())
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VeloButton("Cancel", onClick = { viewModel.cancelCapture(); onBack() }, modifier = Modifier.weight(1f))
                VeloButton(
                    "Save document",
                    onClick = {
                        val purchaseDate = parseDateInput(purchase)
                        val expiryDate = parseDateInput(expiry)
                        val amountValue = parseAmountInput(amount)
                        formError = null
                        when {
                            title.isBlank() -> formError = "Add a title before saving."
                            purchase.isNotBlank() && purchaseDate == null -> formError = "Use a valid purchase date in dd/mm/yyyy format."
                            expiry.isNotBlank() && expiryDate == null -> formError = "Use a valid expiry date in dd/mm/yyyy format."
                            amount.isNotBlank() && amountValue == null -> formError = "Use a valid amount, for example ₹1,234.50."
                            else -> viewModel.saveCapture(
                                draft.copy(
                                    title = title,
                                    merchant = merchant.ifBlank { null },
                                    amount = amountValue?.toPlainString(),
                                    purchaseDate = purchaseDate?.toString(),
                                    expiryDate = expiryDate?.toString() ?: if (expiryEdited) null else draft.expiryDate,
                                    expiryEstimated = if (expiryEdited) false else draft.expiryEstimated
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    accent = true,
                    haptic = VeloHaptic.Save
                )
            }
        }
    }
}

private fun parseDateInput(value: String) = if (value.isBlank()) null else DateAmountParser.parseDate(value)
private fun parseAmountInput(value: String) = if (value.isBlank()) null else DateAmountParser.parseAmount(if (value.contains("₹") || value.contains("Rs", true) || value.contains("INR", true)) value else "₹$value")
