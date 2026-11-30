package com.sakib.mymoviehouse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import com.sakib.mymoviehouse.viewmodel.SettingsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(),
    onBackendUrlUpdated: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preferredQuality by viewModel.preferredQuality.collectAsStateWithLifecycle()
    val preferredAudio by viewModel.preferredAudio.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlistCount.collectAsStateWithLifecycle()
    val continueWatching by viewModel.progressCount.collectAsStateWithLifecycle()

    val filteredCatalogs = state.allCatalogs.filter { cat ->
        val q = state.sectionSearch.trim().lowercase()
        q.isEmpty() ||
            cat.name.lowercase().contains(q) ||
            (cat.addonName?.lowercase()?.contains(q) == true) ||
            cat.type.lowercase().contains(q)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "settings_header") {
            Column {
                Text("Settings", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text(
                    "Backend Server URL, TMDB API, Home Catalogs & Playback",
                    color = GlassColors.TextTertiary,
                    fontSize = 11.sp,
                )
            }
        }

        // 1. Dynamic Backend Base URL (SharedPreferences)
        item(key = "backend_url_card") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = GlassColors.Accent.copy(alpha = 0.45f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.CloudDone, null, tint = GlassColors.AccentHover, modifier = Modifier.size(20.dp))
                        Text("Backend Server URL", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Text(
                        "Saved locally on device. Change this URL anytime to point to your live Render or local Node.js backend without rebuilding the APK.",
                        color = GlassColors.TextTertiary,
                        fontSize = 11.sp,
                    )

                    GlassInputField(
                        value = state.backendUrlInput,
                        onValueChange = { viewModel.onBackendUrlChanged(it) },
                        placeholder = "https://your-backend.onrender.com/",
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPillButton(
                            onClick = {
                                viewModel.saveAndTestBackendUrl()
                                onBackendUrlUpdated()
                            },
                            enabled = !state.isTestingConnection,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (state.isTestingConnection) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                }
                                Text(
                                    if (state.isTestingConnection) "Testing..." else "Save & Test",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        GlassPillButton(
                            onClick = {
                                viewModel.resetDefaultBackendUrl()
                                onBackendUrlUpdated()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.Restore, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(14.dp))
                                Text("Reset", color = GlassColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }

                    if (!state.connectionStatus.isNullOrBlank()) {
                        val isOk = state.isConnectionHealthy == true
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when (state.isConnectionHealthy) {
                                        true -> GlassColors.Emerald.copy(alpha = 0.18f)
                                        false -> GlassColors.Rose.copy(alpha = 0.18f)
                                        null -> Color.White.copy(alpha = 0.08f)
                                    }
                                )
                                .padding(10.dp)
                        ) {
                            Text(
                                text = state.connectionStatus.orEmpty(),
                                color = when (state.isConnectionHealthy) {
                                    true -> GlassColors.Emerald
                                    false -> GlassColors.Rose
                                    null -> GlassColors.TextSecondary
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // 2. TMDB API Key Config
        item(key = "tmdb_key_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Key, null, tint = GlassColors.Gold, modifier = Modifier.size(20.dp))
                        Text("TMDB API Configuration", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Text(
                        "Powers movie/series catalogs, high-res posters, cast filmography, and streaming platform shelves.",
                        color = GlassColors.TextTertiary,
                        fontSize = 11.sp,
                    )

                    GlassInputField(
                        value = state.tmdbKeyInput,
                        onValueChange = { viewModel.onTmdbKeyChanged(it) },
                        placeholder = "TMDB v3 API Key (32-char hex)",
                    )

                    AccentPillButton(
                        onClick = { viewModel.saveAndVerifyTmdbKey() },
                        enabled = !state.isSavingTmdb && state.tmdbKeyInput.isNotBlank(),
                    ) {
                        Text(
                            text = if (state.isSavingTmdb) "Verifying..." else "Save & Verify TMDB Key",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }

                    if (!state.tmdbMessage.isNullOrBlank()) {
                        Text(
                            text = state.tmdbMessage.orEmpty(),
                            color = GlassColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // 3. Playback Preferences
        item(key = "playback_prefs_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Tune, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(20.dp))
                        Text("Playback & Cache", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Text("Preferred Stream Quality", color = GlassColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("auto" to "Auto", "4k" to "4K UHD", "1080p" to "1080p FHD", "720p" to "720p HD").forEach { (key, label) ->
                            val selected = preferredQuality == key
                            GlassPillButton(
                                onClick = { viewModel.setPreferredQuality(key) },
                                containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.3f) else GlassColors.GlassFill,
                                borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color.White else GlassColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Text("Preferred Audio Language", color = GlassColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("auto" to "Auto", "bn" to "Bangla", "hi" to "Hindi", "en" to "English", "multi" to "Dual Audio").forEach { (key, label) ->
                            val selected = preferredAudio == key
                            GlassPillButton(
                                onClick = { viewModel.setPreferredAudio(key) },
                                containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.3f) else GlassColors.GlassFill,
                                borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color.White else GlassColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillButton(onClick = { viewModel.clearContinueWatching() }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.DeleteOutline, null, tint = GlassColors.Rose, modifier = Modifier.size(14.dp))
                                Text("Clear History (${continueWatching.size})", color = GlassColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        GlassPillButton(onClick = { viewModel.clearWatchlist() }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.DeleteOutline, null, tint = GlassColors.Rose, modifier = Modifier.size(14.dp))
                                Text("Clear Watchlist (${watchlist.size})", color = GlassColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 4. Home Catalog Sections Configurator
        item(key = "home_sections_header") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Home Catalog Sections", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                "${state.enabledSectionKeys.size} active on Home screen",
                                color = GlassColors.AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        GlassPillButton(onClick = { viewModel.resetDefaultSections() }) {
                            Text(
                                "Reset 12",
                                color = GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    GlassInputField(
                        value = state.sectionSearch,
                        onValueChange = { viewModel.onSectionSearchChanged(it) },
                        placeholder = "Filter catalog sections...",
                    )

                    if (!state.catalogMessage.isNullOrBlank()) {
                        Text(state.catalogMessage.orEmpty(), color = GlassColors.Emerald, fontSize = 11.sp)
                    }
                }
            }
        }

        if (state.isLoadingCatalogs) {
            item(key = "catalogs_loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GlassColors.Accent, modifier = Modifier.size(22.dp))
                }
            }
        } else {
            items(filteredCatalogs.take(50), key = { it.catalogKey }) { cat ->
                val enabled = state.enabledSectionKeys.contains(cat.catalogKey)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = 12.dp,
                    borderColor = if (enabled) GlassColors.Emerald.copy(alpha = 0.4f) else GlassColors.GlassBorder,
                    onClick = { viewModel.toggleCatalogSection(cat.catalogKey) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${cat.type.uppercase()} • ${cat.addonName ?: cat.addonId.orEmpty()}",
                                color = GlassColors.TextTertiary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (enabled) {
                            Icon(Icons.Filled.CheckCircle, "Enabled", tint = GlassColors.Emerald, modifier = Modifier.size(20.dp))
                        } else {
                            Switch(checked = false, onCheckedChange = { viewModel.toggleCatalogSection(cat.catalogKey) })
                        }
                    }
                }
            }
        }
    }
}
