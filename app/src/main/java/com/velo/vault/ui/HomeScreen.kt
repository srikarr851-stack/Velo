package com.velo.vault.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.velo.vault.AppViewModel
import com.velo.vault.data.DocumentCategory
import com.velo.vault.data.DocumentEntity
import com.velo.vault.data.DateAmountParser
import androidx.activity.result.IntentSenderRequest
import java.io.File

@Composable
fun HomeScreen(
    viewModel: AppViewModel,
    onOpenDocument: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedDocumentModifier: (@Composable (String) -> Modifier)? = null
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    var category by rememberSaveable { mutableStateOf<DocumentCategory?>(null) }
    var newestFirst by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val activity = context as? Activity
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    val scannerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { activityResult ->
        viewModel.externalActivityClosed()
        if (activityResult.resultCode == Activity.RESULT_OK) {
            try {
                val scanned = activityResult.data?.let { intent ->
                    GmsDocumentScanningResult.fromActivityResultIntent(intent)
                }
                val uris = scanned?.pages.orEmpty().mapNotNull { it.imageUri }
                if (uris.isEmpty()) viewModel.scannerFailed("No pages were returned")
                else viewModel.beginCapture(uris)
            } catch (error: Exception) {
                viewModel.scannerFailed(error.message ?: "invalid scanner result")
            }
        } else {
            viewModel.refreshScanner()
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.externalActivityClosed()
        // Always deliver the result so a picker failure/cancellation cannot disappear on Home.
        viewModel.beginCapture(uris)
    }
    val cameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        viewModel.externalActivityClosed()
        val uri = cameraUri
        val file = cameraFile
        if (success && uri != null) viewModel.beginCapture(listOf(uri), cleanupFiles = listOfNotNull(file))
        else file?.let(viewModel::deleteCameraFile)
    }

    fun scan() {
        if (activity == null) return
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(10)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        val scanner = GmsDocumentScanning.getClient(options)
        scanner.getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                viewModel.externalActivityOpened()
                viewModel.scannerOpened()
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { error ->
                viewModel.scannerFailed(error.message ?: "Play services could not start the scanner")
            }
    }

    fun importFiles() {
        viewModel.externalActivityOpened()
        try {
            // SAF lets the user choose PDFs, text, images, and other documents without broad storage permission.
            importLauncher.launch(arrayOf("*/*"))
        } catch (error: Exception) {
            viewModel.externalActivityClosed()
            viewModel.reportImportError(error.message ?: "The system file picker could not be opened.")
        }
    }

    fun camera() {
        val file = viewModel.newCameraFile()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraFile = file
        cameraUri = uri
        viewModel.externalActivityOpened()
        cameraLauncher.launch(uri)
    }

    val selectedCategory = category
    val filtered = uiState.documents
        .filter { selectedCategory == null || it.category == selectedCategory.label }
        .sortedWith(
            compareBy<DocumentEntity> { !it.pinned }
                .thenByDescending { if (newestFirst) it.updatedAt else -it.updatedAt }
                .thenBy { it.title.lowercase() }
        )
    val expiring = uiState.documents
        .filter { !it.expiryDate.isNullOrBlank() }
        .sortedBy { it.expiryDate }
        .take(5)

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { VeloTopBar(onSettings = onOpenSettings) }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text("Find it by meaning.", style = MaterialTheme.typography.displayMedium)
                    Text(
                        "Receipts, warranties and IDs — privately within reach.",
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeloMuted
                    )
                }
            }
            if (uiState.error != null) {
                item {
                    VeloErrorState(uiState.error!!, viewModel::retryVault)
                }
            }
            if (uiState.loading) {
                item { VeloLoadingState() }
            } else if (uiState.documents.isEmpty() && uiState.error == null) {
                item {
                    VeloEmptyState(
                        "Your vault is ready.",
                        "Scan a receipt or import images, PDFs, text, or other files. Velo keeps them private on this phone.",
                        action = {
                            VeloButton("Scan or import", onClick = ::importFiles, modifier = Modifier.padding(top = 20.dp), accent = true)
                        }
                    )
                }
            } else {
                if (expiring.isNotEmpty()) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Text("Expiring soon", style = MaterialTheme.typography.titleLarge)
                            LazyRow(
                                Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(expiring, key = { it.id }) { document ->
                                    ExpiringCard(document, onClick = { onOpenDocument(document.id) })
                                }
                            }
                        }
                    }
                }
                item {
                    CategoryFilters(category) { category = it }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Documents", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            Modifier.heightIn(min = 48.dp).clickable { newestFirst = !newestFirst },
                            shape = RoundedCornerShape(12.dp),
                            color = VeloSurface,
                            border = BorderStroke(1.dp, VeloHairline)
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Sort, contentDescription = null, tint = VeloMuted, modifier = Modifier.size(18.dp))
                                Text(if (newestFirst) "Newest" else "Oldest", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = VeloMuted)
                            }
                        }
                    }
                }
                items(filtered, key = { it.id }) { document ->
                    DocumentCard(
                        document = document,
                        page = uiState.pages.firstOrNull { it.documentId == document.id && it.pageIndex == 0 },
                        viewModel = viewModel,
                        onClick = { onOpenDocument(document.id) },
                        onPin = { viewModel.togglePin(document.id) },
                        modifier = Modifier.padding(horizontal = 20.dp).then(
                            sharedDocumentModifier?.invoke("document-${document.id}") ?: Modifier
                        )
                    )
                }
                if (filtered.isEmpty()) {
                    item {
                        VeloEmptyState("No documents in this category", "Choose All or import another page.")
                    }
                }
            }
        }
        BottomSearchDock(
            onSearch = onOpenSearch,
            onScan = ::scan,
            onImport = ::importFiles,
            onCamera = ::camera
        )
    }
}

@Composable
private fun ExpiringCard(document: DocumentEntity, onClick: () -> Unit) {
    VeloCard(
        modifier = Modifier.width(220.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CountdownRing(document.expiryDate)
            Column(Modifier.padding(start = 12.dp)) {
                Text(document.title, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                MonoText(
                    DateAmountParser.formatDate(document.expiryDate),
                    Modifier.padding(top = 5.dp),
                    color = if (document.expiryEstimated) VeloViolet else VeloCyan,
                    fontSize = 12.sp
                )
                if (document.expiryEstimated) Text("estimated", style = MaterialTheme.typography.labelSmall, color = VeloMuted)
            }
        }
    }
}

@Composable
private fun BottomSearchDock(onSearch: () -> Unit, onScan: () -> Unit, onImport: () -> Unit, onCamera: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            Modifier.weight(1f).heightIn(min = 58.dp).clickable { onSearch() },
            shape = RoundedCornerShape(20.dp),
            color = VeloSurface,
            border = BorderStroke(1.dp, VeloHairline)
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = VeloCyan)
                Text("Ask or search…", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyLarge, color = VeloMuted)
            }
        }
        ExpandableAdd(onScan = onScan, onImport = onImport, onCamera = onCamera)
    }
}
