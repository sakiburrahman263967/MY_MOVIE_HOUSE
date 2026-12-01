package com.sakib.mymoviehouse.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sakib.mymoviehouse.data.model.AddIptvPlaylistRequest
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CloudStreamPlugin
import com.sakib.mymoviehouse.data.model.CloudStreamRepo
import com.sakib.mymoviehouse.data.model.PRESET_ADDONS
import com.sakib.mymoviehouse.data.model.PRESET_CLOUDSTREAM_REPOS
import com.sakib.mymoviehouse.data.model.ProviderResourceItem
import com.sakib.mymoviehouse.ui.components.ServerWakeLoadingCard
import com.sakib.mymoviehouse.ui.components.SpatialBrandingFooter
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import com.sakib.mymoviehouse.viewmodel.AdminTab
import com.sakib.mymoviehouse.viewmodel.SettingsUiState
import com.sakib.mymoviehouse.viewmodel.SettingsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(),
    onOpenLiveTv: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preferredQuality by viewModel.preferredQuality.collectAsStateWithLifecycle()
    val preferredAudio by viewModel.preferredAudio.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlistCount.collectAsStateWithLifecycle()
    val continueWatching by viewModel.progressCount.collectAsStateWithLifecycle()

    // Form states lifted smoothly above LazyColumn so typing never resets on scroll
    var customAddonUrl by remember { mutableStateOf("") }
    var customAddonName by remember { mutableStateOf("") }

    var iptvMode by remember { mutableStateOf("url") } // url | upload | raw | xtream
    var iptvName by remember { mutableStateOf("") }
    var iptvUrl by remember { mutableStateOf("") }
    var iptvRaw by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf("") }
    var uploadedRawContent by remember { mutableStateOf("") }
    var xtreamServer by remember { mutableStateOf("") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }

    var csRepoUrl by remember { mutableStateOf("") }
    var ftpUrl by remember { mutableStateOf("") }
    var embyName by remember { mutableStateOf("") }
    var embyUrl by remember { mutableStateOf("") }
    var embyToken by remember { mutableStateOf("") }
    var embyUser by remember { mutableStateOf("") }
    var embyPass by remember { mutableStateOf("") }

    val groupedHomeCatalogs = remember(state.allCatalogs, state.catalogSourceFilter, state.sectionSearch) {
        val q = state.sectionSearch.trim().lowercase()
        state.allCatalogs.filter { cat ->
            val matchesSource = when (state.catalogSourceFilter) {
                "tmdb" -> (cat.sourceType == "tmdb" || cat.addonId.orEmpty().startsWith("tmdb"))
                "stremio" -> (cat.sourceType == "stremio" || (!cat.addonId.orEmpty().startsWith("tmdb") && !cat.addonId.orEmpty().startsWith("cloudstream") && !cat.addonId.orEmpty().startsWith("cs_")))
                "cloudstream" -> (cat.sourceType == "cloudstream" || cat.addonId.orEmpty().startsWith("cloudstream") || cat.addonId.orEmpty().startsWith("cs_"))
                "adult" -> SettingsViewModel.isAdultCatalogDef(cat)
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                cat.name.lowercase().contains(q) ||
                (cat.addonName?.lowercase()?.contains(q) == true) ||
                SettingsViewModel.catalogGroupName(cat).lowercase().contains(q) ||
                cat.type.lowercase().contains(q)
            matchesSource && matchesSearch
        }.groupBy { SettingsViewModel.catalogGroupName(it) }.entries.toList()
    }

    val context = LocalContext.current
    val m3uFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolvedName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                }
            }.getOrNull() ?: (uri.lastPathSegment ?: "playlist.m3u")

            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.getOrDefault("")

            uploadedFileName = resolvedName
            uploadedRawContent = content
            if (iptvName.isBlank()) {
                iptvName = resolvedName.substringBeforeLast(".")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item(key = "settings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Settings & Admin Hub", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                    Text(
                        "100% On-Device Control Center • Zero Backend Needed",
                        color = GlassColors.TextTertiary,
                        fontSize = 11.sp,
                    )
                }
                GlassPillButton(onClick = { viewModel.loadLocalConfig() }) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reload Config",
                        tint = GlassColors.TextSecondary,
                        modifier = Modifier.padding(9.dp).size(18.dp),
                    )
                }
            }
        }

        // On-Device Engine Status Pill
        item(key = "on_device_engine_pill") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 12.dp,
                borderColor = GlassColors.Emerald.copy(alpha = 0.45f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Memory, null, tint = GlassColors.Emerald, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Standalone On-Device Engine Active", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (state.isLocalProxyRunning) {
                                "Proxy ${state.localProxyUrl} • ${state.loadedCs3Keys.size} .cs3 loaded • Auto Backup ON"
                            } else {
                                "Direct OkHttp / Jsoup / DexClassLoader / LibVLC • Auto Backup ON"
                            },
                            color = GlassColors.AccentCyan,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }

        // 7-Tab Admin Bar
        item(key = "admin_tabs_bar") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminTab.entries) { tab ->
                    val selected = state.activeTab == tab
                    if (selected) {
                        AccentPillButton(onClick = { viewModel.selectAdminTab(tab) }) {
                            Text(
                                text = tab.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        GlassPillButton(onClick = { viewModel.selectAdminTab(tab) }) {
                            Text(
                                text = tab.label,
                                color = GlassColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Feedback Status Banner
        if (!state.statusMessage.isNullOrBlank()) {
            item(key = "admin_status_banner") {
                val color = if (state.isStatusError) GlassColors.Rose else GlassColors.Emerald
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = 12.dp,
                    borderColor = color,
                ) {
                    Text(
                        text = state.statusMessage.orEmpty(),
                        color = color,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Active Tab Body
        when (state.activeTab) {
            AdminTab.ADD_IMPORT -> {
                addImportTabItems(
                    state = state,
                    customAddonUrl = customAddonUrl,
                    onUrlChange = { customAddonUrl = it },
                    customAddonName = customAddonName,
                    onNameChange = { customAddonName = it },
                    onInstallCustom = {
                        viewModel.installAddon(customAddonUrl, customAddonName)
                        customAddonUrl = ""
                        customAddonName = ""
                    },
                    onInstallPreset = { url, name -> viewModel.installAddon(url, name) },
                )
            }

            AdminTab.PROVIDERS -> {
                providersTabItems(
                    state = state,
                    viewModel = viewModel,
                )
            }

            AdminTab.INSTALLED_ADDONS -> {
                installedAddonsTabItems(
                    state = state,
                    viewModel = viewModel,
                )
            }

            AdminTab.LIVE_TV -> {
                liveTvTabItems(
                    state = state,
                    viewModel = viewModel,
                    iptvMode = iptvMode,
                    onModeChange = { iptvMode = it },
                    iptvName = iptvName,
                    onNameChange = { iptvName = it },
                    iptvUrl = iptvUrl,
                    onUrlChange = { iptvUrl = it },
                    iptvRaw = iptvRaw,
                    onRawChange = { iptvRaw = it },
                    uploadedFileName = uploadedFileName,
                    uploadedRawContent = uploadedRawContent,
                    onPickM3uFile = { m3uFilePicker.launch("*/*") },
                    xtreamServer = xtreamServer,
                    onXtreamServerChange = { xtreamServer = it },
                    xtreamUser = xtreamUser,
                    onXtreamUserChange = { xtreamUser = it },
                    xtreamPass = xtreamPass,
                    onXtreamPassChange = { xtreamPass = it },
                    onOpenLiveTv = onOpenLiveTv,
                    onResetForms = {
                        iptvName = ""
                        iptvUrl = ""
                        iptvRaw = ""
                        uploadedFileName = ""
                        uploadedRawContent = ""
                        xtreamServer = ""
                        xtreamUser = ""
                        xtreamPass = ""
                    },
                )
            }

            AdminTab.CLOUDSTREAM -> {
                cloudStreamTabItems(
                    state = state,
                    viewModel = viewModel,
                    csRepoUrl = csRepoUrl,
                    onCsRepoUrlChange = { csRepoUrl = it },
                    ftpUrl = ftpUrl,
                    onFtpUrlChange = { ftpUrl = it },
                    embyName = embyName,
                    onEmbyNameChange = { embyName = it },
                    embyUrl = embyUrl,
                    onEmbyUrlChange = { embyUrl = it },
                    embyToken = embyToken,
                    onEmbyTokenChange = { embyToken = it },
                    embyUser = embyUser,
                    onEmbyUserChange = { embyUser = it },
                    embyPass = embyPass,
                    onEmbyPassChange = { embyPass = it },
                    onClearCsRepoUrl = { csRepoUrl = "" },
                    onClearFtp = { ftpUrl = "" },
                    onClearEmby = {
                        embyName = ""
                        embyUrl = ""
                        embyToken = ""
                        embyUser = ""
                        embyPass = ""
                    },
                )
            }

            AdminTab.TMDB -> {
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
                                "Powers movie/series catalogs, high-res posters, cast bio & filmography, and streaming platform shelves.",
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
                                enabled = !state.isSavingTmdb,
                            ) {
                                Text(
                                    text = if (state.isSavingTmdb) "Verifying..." else if (state.tmdbKeyInput.isBlank()) "Clear Key" else "Save & Verify TMDB Key",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                            if (!state.tmdbMessage.isNullOrBlank()) {
                                Text(
                                    text = state.tmdbMessage.orEmpty(),
                                    color = if (state.isTmdbError) GlassColors.Rose else GlassColors.AccentCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            AdminTab.HOME_CATALOG -> {
                homeCatalogTabItems(
                    state = state,
                    groupedCatalogs = groupedHomeCatalogs,
                    viewModel = viewModel,
                )
            }
        }

        // Playback Quality, Audio Language & Storage Clear (Always Accessible)
        item(key = "playback_prefs_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Tune, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(20.dp))
                        Text("Playback Preferences & Local Data", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

        item(key = "settings_footer") {
            SpatialBrandingFooter()
        }
    }
}

private fun LazyListScope.addImportTabItems(
    state: SettingsUiState,
    customAddonUrl: String,
    onUrlChange: (String) -> Unit,
    customAddonName: String,
    onNameChange: (String) -> Unit,
    onInstallCustom: () -> Unit,
    onInstallPreset: (url: String, name: String) -> Unit,
) {
    // 3 Summary Metric Cards
    item(key = "summary_metrics_row") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricSummaryCard(
                label = "Active Addons",
                value = "${state.addons.count { it.enabled }} / ${state.addons.size}",
                accent = GlassColors.AccentCyan,
                modifier = Modifier.weight(1f),
            )
            MetricSummaryCard(
                label = "Providers",
                value = "${state.providerResources.count { it.enabled }} / ${state.providerResources.size}",
                accent = GlassColors.Emerald,
                modifier = Modifier.weight(1f),
            )
            MetricSummaryCard(
                label = "Live TV",
                value = "${state.iptvPlaylists.count { it.enabled }} PL (${state.iptvChannelCount})",
                accent = GlassColors.Gold,
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Custom Stremio/Nuvio Manifest URL Installer
    item(key = "add_custom_addon_card") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Install Custom Stremio / Nuvio Addon", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "Paste any Stremio or Nuvio manifest.json URL (Torrentio, MediaFusion, WebStreamr, Sootio, CyberFlix).",
                    color = GlassColors.TextTertiary,
                    fontSize = 11.sp,
                )
                GlassInputField(
                    value = customAddonUrl,
                    onValueChange = onUrlChange,
                    placeholder = "https://example.com/manifest.json",
                )
                GlassInputField(
                    value = customAddonName,
                    onValueChange = onNameChange,
                    placeholder = "Optional display name",
                )
                AccentPillButton(
                    onClick = onInstallCustom,
                    enabled = !state.isSubmitting && customAddonUrl.isNotBlank(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (state.isSubmitting) "Installing..." else "Install Addon",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    // Quick Install Presets
    item(key = "quick_presets_header") {
        Text("Quick Install Addon Presets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }

    items(PRESET_ADDONS, key = { "preset_${it.id}" }) { preset ->
        val alreadyInstalled = state.addons.any {
            it.url.equals(preset.url, ignoreCase = true) ||
                it.name.contains(preset.name.substringBefore(" "), ignoreCase = true)
        }
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(preset.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(GlassColors.Accent.copy(alpha = 0.2f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(preset.badge, color = GlassColors.AccentHover, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(preset.description, color = GlassColors.TextTertiary, fontSize = 11.sp, maxLines = 2)
                }
                if (alreadyInstalled) {
                    Icon(Icons.Filled.CheckCircle, "Installed", tint = GlassColors.Emerald, modifier = Modifier.size(22.dp))
                } else {
                    GlassPillButton(
                        onClick = { onInstallPreset(preset.url, preset.name) },
                        enabled = !state.isSubmitting,
                    ) {
                        Text(
                            "Install",
                            color = GlassColors.AccentHover,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricSummaryCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        contentPadding = 12.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = GlassColors.TextTertiary, fontSize = 10.sp, maxLines = 1)
            Text(value, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.providersTabItems(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "providers_controls") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Unified Providers & Resources (${state.providerResources.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                GlassInputField(
                    value = state.providerSearch,
                    onValueChange = { viewModel.onProviderSearchChanged(it) },
                    placeholder = "Search all Stremio, Direct, BDIX & CloudStream sources...",
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to "All",
                        "active" to "Active",
                        "disabled" to "Disabled",
                        "stremio" to "Stremio",
                        "bdix" to "BDIX",
                        "cloudstream" to "CloudStream",
                    ).forEach { (key, label) ->
                        val selected = state.providerFilter == key
                        GlassPillButton(
                            onClick = { viewModel.setProviderFilter(key) },
                            containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.3f) else GlassColors.GlassFill,
                            borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        onClick = { viewModel.turnOnAllShownProviders() },
                        containerColor = GlassColors.Emerald.copy(alpha = 0.18f),
                        borderColor = GlassColors.Emerald.copy(alpha = 0.5f),
                    ) {
                        Text(
                            "Turn ON All Shown (${state.filteredProviders.size})",
                            color = GlassColors.Emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    GlassPillButton(
                        onClick = { viewModel.turnOffAllShownProviders() },
                        containerColor = GlassColors.Rose.copy(alpha = 0.18f),
                        borderColor = GlassColors.Rose.copy(alpha = 0.5f),
                    ) {
                        Text(
                            "Turn OFF All Shown",
                            color = GlassColors.Rose,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }

    itemsIndexed(state.filteredProviders, key = { idx, it -> "prov_${idx}_${it.id}" }) { _, item ->
        ProviderResourceCard(
            item = item,
            onToggle = { viewModel.toggleProviderResource(item) },
        )
    }
}

@Composable
private fun ProviderResourceCard(
    item: ProviderResourceItem,
    onToggle: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = 12.dp,
        borderColor = if (item.enabled) GlassColors.Emerald.copy(alpha = 0.38f) else GlassColors.GlassBorder,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(GlassColors.Accent.copy(alpha = 0.22f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(item.category.uppercase(), color = GlassColors.AccentHover, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = buildString {
                        append(item.groupName)
                        if (item.description.isNotBlank()) append(" • ${item.description}")
                    },
                    color = GlassColors.TextTertiary,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = item.enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = GlassColors.Emerald,
                ),
            )
        }
    }
}

private fun LazyListScope.installedAddonsTabItems(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "installed_addons_header_row") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Installed Stremio / Nuvio Addons (${state.addons.size})",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            GlassPillButton(
                onClick = { viewModel.refreshAddonsHealth() },
                enabled = !state.isRefreshingAddons,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (state.isRefreshingAddons) {
                        CircularProgressIndicator(color = GlassColors.AccentCyan, modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        text = if (state.isRefreshingAddons) "Checking..." else "Refresh Addons",
                        color = GlassColors.AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    itemsIndexed(state.addons, key = { idx, it -> "inst_${idx}_${it.id}" }) { _, addon ->
        val health = state.addonHealthMap[addon.id]
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Extension,
                    contentDescription = null,
                    tint = if (addon.enabled) GlassColors.AccentHover else GlassColors.TextTertiary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = addon.name.ifBlank { addon.id },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (addon.builtin) {
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(GlassColors.AccentCyan.copy(alpha = 0.2f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text("Built-in", color = GlassColors.AccentCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (health != null) {
                            val isOk = health.status == "ok"
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(if (isOk) GlassColors.Emerald.copy(alpha = 0.2f) else GlassColors.Rose.copy(alpha = 0.2f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isOk) "${health.latency ?: 0}ms" else (health.error ?: "Error"),
                                    color = if (isOk) GlassColors.Emerald else GlassColors.Rose,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(
                        text = addon.url,
                        color = GlassColors.TextTertiary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = addon.enabled,
                    onCheckedChange = { viewModel.toggleAddon(addon.id) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GlassColors.Accent),
                )
                if (!addon.builtin) {
                    IconButton(onClick = { viewModel.removeAddon(addon.id) }) {
                        Icon(Icons.Filled.Delete, "Remove Addon", tint = GlassColors.Rose)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.liveTvTabItems(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    iptvMode: String,
    onModeChange: (String) -> Unit,
    iptvName: String,
    onNameChange: (String) -> Unit,
    iptvUrl: String,
    onUrlChange: (String) -> Unit,
    iptvRaw: String,
    onRawChange: (String) -> Unit,
    uploadedFileName: String,
    uploadedRawContent: String,
    onPickM3uFile: () -> Unit,
    xtreamServer: String,
    onXtreamServerChange: (String) -> Unit,
    xtreamUser: String,
    onXtreamUserChange: (String) -> Unit,
    xtreamPass: String,
    onXtreamPassChange: (String) -> Unit,
    onOpenLiveTv: () -> Unit,
    onResetForms: () -> Unit,
) {
    item(key = "livetv_actions_bar") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live TV & IPTV Manager", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${state.iptvPlaylists.size} playlists • ${state.iptvChannelCount} active channels", color = GlassColors.AccentCyan, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        onClick = { viewModel.refreshIptvChannels() },
                        enabled = !state.isRefreshingIptv,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (state.isRefreshingIptv) "Refreshing..." else "Refresh Channels",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    AccentPillButton(onClick = onOpenLiveTv) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.LiveTv, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Open Live TV Page ->", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    item(key = "livetv_add_playlist_card") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add IPTV Playlist", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "url" to "M3U URL",
                        "upload" to "Upload M3U File",
                        "raw" to "Paste Raw M3U",
                        "xtream" to "Xtream Codes",
                    ).forEach { (key, label) ->
                        val selected = iptvMode == key
                        GlassPillButton(
                            onClick = { onModeChange(key) },
                            containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.3f) else GlassColors.GlassFill,
                            borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                        ) {
                            Text(
                                label,
                                color = if (selected) Color.White else GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                GlassInputField(
                    value = iptvName,
                    onValueChange = onNameChange,
                    placeholder = "Playlist Name (e.g. Bangla Sports IPTV)",
                )

                when (iptvMode) {
                    "url" -> {
                        GlassInputField(
                            value = iptvUrl,
                            onValueChange = onUrlChange,
                            placeholder = "https://iptv-org.github.io/iptv/index.m3u",
                        )
                    }
                    "upload" -> {
                        GlassPillButton(onClick = onPickM3uFile) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.UploadFile, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (uploadedFileName.isBlank()) "Choose .m3u / .m3u8 File" else "Selected: $uploadedFileName (${uploadedRawContent.length} chars)",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    "raw" -> {
                        GlassInputField(
                            value = iptvRaw,
                            onValueChange = onRawChange,
                            placeholder = "#EXTM3U\n#EXTINF:-1,Channel Name\nhttp://...",
                            singleLine = false,
                        )
                    }
                    "xtream" -> {
                        GlassInputField(value = xtreamServer, onValueChange = onXtreamServerChange, placeholder = "http://iptvserver.net:8080")
                        GlassInputField(value = xtreamUser, onValueChange = onXtreamUserChange, placeholder = "Xtream Username")
                        GlassInputField(value = xtreamPass, onValueChange = onXtreamPassChange, placeholder = "Xtream Password", isPassword = true)
                    }
                }

                val canSubmit = when (iptvMode) {
                    "url" -> iptvUrl.isNotBlank()
                    "upload" -> uploadedRawContent.isNotBlank()
                    "raw" -> iptvRaw.isNotBlank()
                    else -> xtreamServer.isNotBlank() && xtreamUser.isNotBlank()
                }
                AccentPillButton(
                    enabled = !state.isSubmitting && canSubmit,
                    onClick = {
                        val req = when (iptvMode) {
                            "url" -> AddIptvPlaylistRequest(
                                name = iptvName.trim().ifBlank { "Custom M3U Playlist" },
                                type = "m3u",
                                url = iptvUrl.trim(),
                            )
                            "upload" -> AddIptvPlaylistRequest(
                                name = iptvName.trim().ifBlank { uploadedFileName.ifBlank { "Uploaded M3U" } },
                                type = "raw",
                                rawContent = uploadedRawContent,
                            )
                            "raw" -> AddIptvPlaylistRequest(
                                name = iptvName.trim().ifBlank { "Pasted M3U" },
                                type = "raw",
                                rawContent = iptvRaw,
                            )
                            else -> AddIptvPlaylistRequest(
                                name = iptvName.trim().ifBlank { "Xtream Codes IPTV" },
                                type = "xtream",
                                serverUrl = xtreamServer.trim(),
                                username = xtreamUser.trim(),
                                password = xtreamPass.trim(),
                            )
                        }
                        viewModel.addIptvPlaylist(req)
                        onResetForms()
                    },
                ) {
                    Text(
                        text = if (state.isSubmitting) "Connecting..." else "+ Add Playlist",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }

    item(key = "iptv_playlists_header") {
        Text(
            "Configured IPTV Playlists (${state.iptvPlaylists.size})",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }

    itemsIndexed(state.iptvPlaylists, key = { idx, it -> "pl_cfg_${idx}_${it.id}" }) { _, pl ->
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "${pl.type.uppercase()} • ${pl.url ?: pl.serverUrl ?: "Raw M3U"}",
                        color = GlassColors.TextTertiary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(checked = pl.enabled, onCheckedChange = { viewModel.toggleIptvPlaylist(pl.id) })
                if (!pl.builtin) {
                    IconButton(onClick = { viewModel.removeIptvPlaylist(pl.id) }) {
                        Icon(Icons.Filled.Delete, "Remove Playlist", tint = GlassColors.Rose)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.cloudStreamTabItems(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    csRepoUrl: String,
    onCsRepoUrlChange: (String) -> Unit,
    ftpUrl: String,
    onFtpUrlChange: (String) -> Unit,
    embyName: String,
    onEmbyNameChange: (String) -> Unit,
    embyUrl: String,
    onEmbyUrlChange: (String) -> Unit,
    embyToken: String,
    onEmbyTokenChange: (String) -> Unit,
    embyUser: String,
    onEmbyUserChange: (String) -> Unit,
    embyPass: String,
    onEmbyPassChange: (String) -> Unit,
    onClearCsRepoUrl: () -> Unit,
    onClearFtp: () -> Unit,
    onClearEmby: () -> Unit,
) {
    item(key = "cs_master_control") {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (state.csMasterEnabled) GlassColors.Emerald.copy(alpha = 0.45f) else GlassColors.Rose.copy(alpha = 0.4f),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CloudStream (.cs3) & BDIX Engine", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = if (state.csMasterEnabled) {
                                "Proxy ${state.localProxyUrl} • ${state.loadedCs3Keys.size} .cs3 DexClassLoader active"
                            } else "Engine Paused",
                            color = GlassColors.AccentCyan,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = state.csMasterEnabled,
                        onCheckedChange = { viewModel.toggleCloudStreamMaster() },
                        colors = SwitchDefaults.colors(checkedTrackColor = GlassColors.Emerald),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        onClick = { viewModel.setAllCloudStreamPluginsGlobally(true) },
                        containerColor = GlassColors.Emerald.copy(alpha = 0.16f),
                        borderColor = GlassColors.Emerald.copy(alpha = 0.5f),
                    ) {
                        Text(
                            "Enable All Plugins",
                            color = GlassColors.Emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    GlassPillButton(
                        onClick = { viewModel.setAllCloudStreamPluginsGlobally(false) },
                        containerColor = GlassColors.Rose.copy(alpha = 0.16f),
                        borderColor = GlassColors.Rose.copy(alpha = 0.5f),
                    ) {
                        Text(
                            "Disable All Plugins",
                            color = GlassColors.Rose,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }

    // Preset Repos
    item(key = "cs_presets_header") {
        Text("Preset BDIX & CloudStream Repos", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }

    items(PRESET_CLOUDSTREAM_REPOS, key = { "csp_${it.url}" }) { preset ->
        val installed = state.csRepos.any { it.url == preset.url || it.rawUrl == preset.url }
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(preset.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(GlassColors.Emerald.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(preset.badge, color = GlassColors.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(preset.description, color = GlassColors.TextTertiary, fontSize = 11.sp)
                if (installed) {
                    Text("Installed", color = GlassColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else {
                    AccentPillButton(
                        onClick = { viewModel.addCloudStreamRepo(preset.url) },
                        enabled = !state.isSubmitting,
                    ) {
                        Text(
                            "+ Install Repository",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }

    // Custom Repo URL
    item(key = "cs_custom_repo_form") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add Custom CloudStream Repo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                GlassInputField(
                    value = csRepoUrl,
                    onValueChange = onCsRepoUrlChange,
                    placeholder = "https://raw.githubusercontent.com/.../repo.json",
                )
                AccentPillButton(
                    onClick = {
                        viewModel.addCloudStreamRepo(csRepoUrl)
                        onClearCsRepoUrl()
                    },
                    enabled = !state.isSubmitting && csRepoUrl.isNotBlank(),
                ) {
                    Text(
                        if (state.isSubmitting) "Fetching Repo..." else "Add Repository",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }

    // Repo Accordions
    itemsIndexed(state.csRepos, key = { idx, it -> "csrepo_${idx}_${it.id}" }) { _, repo ->
        SettingsCloudStreamRepoAccordion(
            repo = repo,
            isExpanded = state.expandedRepoId == repo.id,
            pluginSearch = state.csPluginSearch,
            loadedCs3Keys = state.loadedCs3Keys,
            loadingCs3Key = state.loadingCs3Key,
            onSearchChanged = { viewModel.onCsPluginSearchChanged(it) },
            onToggleRepo = { viewModel.toggleCloudStreamRepo(repo.id) },
            onToggleExpand = { viewModel.toggleExpandedRepo(repo.id) },
            onRemoveRepo = { viewModel.removeCloudStreamRepo(repo.id) },
            onTogglePlugin = { pluginKey -> viewModel.toggleCloudStreamPlugin(repo.id, pluginKey) },
            onLoadCs3 = { plugin -> viewModel.installOrUnloadCs3Plugin(plugin) },
            onEnableAll = { viewModel.enableAllCloudStreamPlugins(repo.id) },
            onDisableAll = { viewModel.disableAllCloudStreamPlugins(repo.id) },
        )
    }

    // Custom FTP Servers
    item(key = "cs_ftp_card") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Custom FTP / BDIX Directory Servers", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "Scanned natively via Jsoup HTML parsing inside the app.",
                    color = GlassColors.TextTertiary,
                    fontSize = 11.sp,
                )
                GlassInputField(
                    value = ftpUrl,
                    onValueChange = onFtpUrlChange,
                    placeholder = "http://172.16.50.7/ or https://media.example.com/",
                )
                AccentPillButton(
                    onClick = {
                        viewModel.addFtpServer(ftpUrl)
                        onClearFtp()
                    },
                    enabled = ftpUrl.isNotBlank(),
                ) {
                    Text(
                        "+ Add FTP Server",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }

    itemsIndexed(state.ftpServers, key = { idx, it -> "cs_ftp_${idx}_$it" }) { _, serverUrl ->
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = serverUrl,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.removeFtpServer(serverUrl) }) {
                    Icon(Icons.Filled.Delete, "Remove FTP", tint = GlassColors.Rose)
                }
            }
        }
    }

    // Emby Media Servers
    item(key = "cs_emby_card") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Emby Media Servers (X-Emby-Token)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                GlassInputField(value = embyName, onValueChange = onEmbyNameChange, placeholder = "Server Name (e.g. Home Emby)")
                GlassInputField(value = embyUrl, onValueChange = onEmbyUrlChange, placeholder = "https://emby.example.com")
                GlassInputField(value = embyToken, onValueChange = onEmbyTokenChange, placeholder = "X-Emby-Token / API Key (optional if guest)")
                GlassInputField(value = embyUser, onValueChange = onEmbyUserChange, placeholder = "Username (optional)")
                GlassInputField(value = embyPass, onValueChange = onEmbyPassChange, placeholder = "Password (optional)", isPassword = true)
                AccentPillButton(
                    onClick = {
                        viewModel.addEmbyServer(embyName, embyUrl, embyToken, embyUser, embyPass)
                        onClearEmby()
                    },
                    enabled = embyUrl.isNotBlank(),
                ) {
                    Text(
                        "+ Save Emby Server",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }

    itemsIndexed(state.embyServers, key = { idx, it -> "cs_emby_${idx}_${it.id}" }) { _, srv ->
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(srv.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(srv.serverUrl, color = GlassColors.TextTertiary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = srv.enabled, onCheckedChange = { viewModel.toggleEmbyServer(srv.id) })
                if (!srv.builtin) {
                    IconButton(onClick = { viewModel.removeEmbyServer(srv.id) }) {
                        Icon(Icons.Filled.Delete, "Remove Emby", tint = GlassColors.Rose)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCloudStreamRepoAccordion(
    repo: CloudStreamRepo,
    isExpanded: Boolean,
    pluginSearch: String,
    loadedCs3Keys: Set<String>,
    loadingCs3Key: String?,
    onSearchChanged: (String) -> Unit,
    onToggleRepo: () -> Unit,
    onToggleExpand: () -> Unit,
    onRemoveRepo: () -> Unit,
    onTogglePlugin: (String) -> Unit,
    onLoadCs3: (CloudStreamPlugin) -> Unit,
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit,
) {
    val activeCount = repo.plugins.count { it.enabled }

    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(repo.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("$activeCount / ${repo.plugins.size} extensions active", color = GlassColors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Switch(checked = repo.enabled, onCheckedChange = { onToggleRepo() })
                if (!repo.builtin) {
                    IconButton(onClick = onRemoveRepo) {
                        Icon(Icons.Filled.Delete, "Remove Repo", tint = GlassColors.Rose)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isExpanded) "Hide Extensions" else "Manage Extensions (${repo.plugins.size})",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = GlassColors.TextSecondary,
                )
            }

            if (isExpanded) {
                GlassInputField(
                    value = pluginSearch,
                    onValueChange = onSearchChanged,
                    placeholder = "Filter extensions (e.g. DhakaFlix, ICC, Cine)...",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(onClick = onEnableAll) {
                        Text("Enable All", color = GlassColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    GlassPillButton(onClick = onDisableAll) {
                        Text("Disable All", color = GlassColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }

                val allMatchedPlugins = repo.plugins.filter {
                    pluginSearch.isBlank() || it.name.contains(pluginSearch.trim(), ignoreCase = true)
                }
                val filteredPlugins = allMatchedPlugins.take(60)
                if (allMatchedPlugins.size > 60) {
                    Text(
                        text = "Showing 60 of ${allMatchedPlugins.size} extensions — type above to filter",
                        color = GlassColors.TextTertiary,
                        fontSize = 10.sp,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredPlugins.forEach { plugin ->
                        val isLoadedCs3 = loadedCs3Keys.contains(plugin.pluginKey)
                        val isLoadingThis = loadingCs3Key == plugin.pluginKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .clickable { onTogglePlugin(plugin.pluginKey) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plugin.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${(plugin.language ?: "MULTI").uppercase()} • ${if (plugin.enabled) "ON" else "OFF"}",
                                    color = if (plugin.enabled) GlassColors.TextTertiary else GlassColors.Rose,
                                    fontSize = 10.sp,
                                )
                            }
                            if (!plugin.url.isNullOrBlank()) {
                                GlassPillButton(
                                    onClick = { onLoadCs3(plugin) },
                                    enabled = !isLoadingThis,
                                    containerColor = if (isLoadedCs3) GlassColors.Emerald.copy(alpha = 0.22f) else GlassColors.GlassFill,
                                    borderColor = if (isLoadedCs3) GlassColors.Emerald else GlassColors.GlassBorder,
                                ) {
                                    Text(
                                        text = when {
                                            isLoadingThis -> "Loading..."
                                            isLoadedCs3 -> "Loaded .cs3"
                                            else -> "Load .cs3"
                                        },
                                        color = if (isLoadedCs3) GlassColors.Emerald else GlassColors.AccentCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.homeCatalogTabItems(
    state: SettingsUiState,
    groupedCatalogs: List<Map.Entry<String, List<Catalog>>>,
    viewModel: SettingsViewModel,
) {
    val q = state.sectionSearch.trim().lowercase()

    item(key = "home_catalog_controls") {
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
                            "${state.enabledSectionKeys.size} active / ${state.allCatalogs.size} total catalogs",
                            color = GlassColors.AccentCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(onClick = { viewModel.expandAllCatalogGroups() }) {
                        Text("Expand All", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                    }
                    GlassPillButton(onClick = { viewModel.collapseAllCatalogGroups() }) {
                        Text("Collapse All", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                    }
                    GlassPillButton(onClick = { viewModel.resetDefaultSections() }) {
                        Text("Reset Default (12)", color = GlassColors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                    }
                    GlassPillButton(onClick = { viewModel.disableAllSections() }) {
                        Text("Disable All", color = GlassColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                    }
                }

                GlassInputField(
                    value = state.sectionSearch,
                    onValueChange = { viewModel.onSectionSearchChanged(it) },
                    placeholder = "Filter all catalog sections...",
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to "All",
                        "tmdb" to "TMDB",
                        "stremio" to "Stremio",
                        "cloudstream" to "CloudStream",
                        "adult" to "Adult",
                    ).forEach { (key, label) ->
                        val selected = state.catalogSourceFilter == key
                        GlassPillButton(
                            onClick = { viewModel.setCatalogSourceFilter(key) },
                            containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.3f) else GlassColors.GlassFill,
                            borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                        ) {
                            Text(
                                label,
                                color = if (selected) Color.White else GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (!state.catalogMessage.isNullOrBlank()) {
                    Text(state.catalogMessage.orEmpty(), color = GlassColors.Emerald, fontSize = 11.sp)
                }
            }
        }
    }

    if (state.isLoadingCatalogs) {
        item(key = "catalogs_loading_spinner") {
            ServerWakeLoadingCard(
                title = "Loading All Home Catalog Sections...",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        groupedCatalogs.forEachIndexed { gIdx, (groupName, groupCatalogs) ->
            val isExpanded = state.expandedCatalogGroups.contains(groupName) || q.isNotEmpty()
            val activeInGroup = groupCatalogs.count { state.enabledSectionKeys.contains(it.catalogKey) }

            item(key = "cat_grp_header_${gIdx}_$groupName") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = 12.dp,
                    borderColor = if (activeInGroup > 0) GlassColors.AccentCyan.copy(alpha = 0.4f) else GlassColors.GlassBorder,
                    onClick = { viewModel.toggleCatalogGroupExpanded(groupName) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(groupName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "$activeInGroup / ${groupCatalogs.size} catalogs active",
                                color = GlassColors.AccentCyan,
                                fontSize = 11.sp,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillButton(onClick = { viewModel.toggleCatalogGroupSelection(groupName) }) {
                                Text(
                                    text = if (activeInGroup == groupCatalogs.size && groupCatalogs.isNotEmpty()) "All ON" else "Toggle Group",
                                    color = if (activeInGroup == groupCatalogs.size) GlassColors.Emerald else GlassColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = GlassColors.TextSecondary,
                            )
                        }
                    }
                }
            }

            if (isExpanded) {
                itemsIndexed(groupCatalogs, key = { cIdx, cat -> "cat_item_${gIdx}_${cIdx}_${cat.catalogKey}" }) { _, cat ->
                    val enabled = state.enabledSectionKeys.contains(cat.catalogKey)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = 11.dp,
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
}
