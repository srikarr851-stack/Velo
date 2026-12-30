package com.velo.vault.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.velo.vault.data.SearchHit
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(viewModel: AppViewModel, onBack: () -> Unit, onOpenDocument: (String) -> Unit) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(uiState.searchQuery) }
    val rise = remember { Animatable(if (LocalVeloSettings.current.reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!LocalVeloSettings.current.reducedMotion) rise.animateTo(1f, MotionTokens.gentle)
    }
    LaunchedEffect(query) {
        delay(300)
        viewModel.searchDocuments(query)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to documents", tint = VeloText)
            }
            Text("Search", style = MaterialTheme.typography.headlineMedium)
        }
        SearchField(
            value = query,
            onValueChange = { query = it },
            onSearch = { viewModel.searchDocuments(it) },
            searching = uiState.searchLoading,
            modifier = Modifier.padding(horizontal = 20.dp).graphicsLayer { translationY = (1f - rise.value) * 28.dp.toPx() }
        )
        LazyColumn(
            Modifier.fillMaxSize().padding(top = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (query.isBlank()) {
                item {
                    VeloEmptyState(
                        "Ask in your own words.",
                        "Try “when does my laptop warranty expire?” or “how much did I pay?” Semantic and keyword matching happen on this phone."
                    )
                }
            } else if (uiState.searchLoading) {
                item { VeloLoadingState("Reading the on-device index…") }
            } else {
                uiState.ai.answer?.let { answer ->
                    item {
                        VeloCard {
                            Text("GEMINI NANO · GROUNDED ANSWER", color = VeloViolet, style = MaterialTheme.typography.labelLarge)
                            Text(answer, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineMedium)
                            if (uiState.ai.citations.isNotEmpty()) {
                                Text(
                                    "Sources: " + uiState.ai.citations.joinToString(", "),
                                    Modifier.padding(top = 12.dp),
                                    color = VeloMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                uiState.ai.error?.let { error ->
                    item { Text(error, color = VeloRose, style = MaterialTheme.typography.bodySmall) }
                }
                if (uiState.searchHits.isEmpty()) {
                    item {
                        VeloEmptyState(
                            "No good match",
                            "No retrieved line is confident enough. Try a merchant, document title, date, or a shorter phrase."
                        )
                    }
                } else {
                    uiState.searchHits.firstOrNull()?.let { hit ->
                        item { KeyAnswerCard(hit, onClick = { onOpenDocument(hit.document.id) }) }
                    }
                    items(uiState.searchHits, key = { hit -> (hit.chunk?.id ?: hit.document.id) }) { hit ->
                        SearchResultCard(
                            hit,
                            onClick = { onOpenDocument(hit.document.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyAnswerCard(hit: SearchHit, onClick: () -> Unit) {
    VeloCard(onClick = onClick) {
        Text("KEY ANSWER", color = VeloCyan, style = MaterialTheme.typography.labelLarge)
        MonoText(hit.keyAnswer, Modifier.padding(top = 8.dp), color = VeloText, fontSize = 30.sp)
        Text(hit.document.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        MatchHighlight(hit.matchedLine, Modifier.padding(top = 12.dp).fillMaxWidth())
    }
}

@Composable
private fun SearchResultCard(hit: SearchHit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    VeloCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hit.document.title, style = MaterialTheme.typography.titleMedium)
                Text(hit.document.category, color = VeloMuted, style = MaterialTheme.typography.labelSmall)
            }
            MonoText(
                if (hit.semanticScore != null) "semantic + keyword" else "keyword",
                color = VeloViolet,
                fontSize = 10.sp
            )
        }
        MatchHighlight(hit.matchedLine, Modifier.padding(top = 10.dp).fillMaxWidth())
    }
}
