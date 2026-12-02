package com.sakib.mymoviehouse.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakib.mymoviehouse.data.model.AddonScanStatus
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape

private data class ResourceSourceGroup(
    val key: String,
    val label: String,
    val streams: List<ResolvedStream>,
)

/**
 * Single self-contained scrollable container holding all fetched streams/resources/servers
 * for a title:
 * - Fixed max height with its own vertical scroll (outer page/player does not scroll with it)
 * - Live streaming updates as each source responds
 * - Clear parent Addon/Source attribution on every card + per-source filter pills + Group view toggle
 * - Sorted: selected first -> quality (high to low) -> size
 * - Failed / timed-out source rows with individual Retry action
 * - Collapsible / expandable header
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResourceStreamsBox(
    streams: List<ResolvedStream>,
    selectedStreamUrl: String?,
    addonStatuses: List<AddonScanStatus>,
    isLoading: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectStream: (ResolvedStream) -> Unit,
    onRetrySource: (String) -> Unit,
    onRefreshAll: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Resources & Streams",
    maxListHeight: Dp = 320.dp,
) {
    var selectedSourceKey by remember { mutableStateOf<String?>(null) }
    var groupBySource by remember { mutableStateOf(false) }

    val sortedStreams = remember(streams, selectedStreamUrl) {
        StreamUrlResolver.sortStreamsForResourceBox(streams, selectedStreamUrl)
    }

    val sourceGroups = remember(sortedStreams) {
        val statusNameMap = addonStatuses.associate { it.id to it.name }
        sortedStreams
            .groupBy { st -> st.addonLabel.ifBlank { statusNameMap[st.addonId] ?: st.addonId.ifBlank { "Direct Source" } } }
            .entries
            .map { (label, groupStreams) ->
                ResourceSourceGroup(
                    key = label.lowercase(),
                    label = label,
                    streams = groupStreams,
                )
            }
            .sortedByDescending { grp ->
                grp.streams.any { selectedStreamUrl != null && it.playableUrl == selectedStreamUrl }
            }
    }

    val activeSourceKey = if (selectedSourceKey != null && sourceGroups.any { it.key == selectedSourceKey }) {
        selectedSourceKey
    } else {
        null
    }

    val displayedStreams = remember(sortedStreams, activeSourceKey, sourceGroups) {
        if (activeSourceKey == null) sortedStreams
        else sourceGroups.firstOrNull { it.key == activeSourceKey }?.streams.orEmpty()
    }

    val failedSources = remember(addonStatuses) {
        addonStatuses.filter { it.status == "error" }
    }
    val loadingSourcesCount = remember(addonStatuses) {
        addonStatuses.count { it.status == "loading" }
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = 14.dp,
        borderColor = if (selectedStreamUrl != null) GlassColors.Accent.copy(alpha = 0.45f) else GlassColors.GlassBorder,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row (always visible; tap to collapse/expand)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isLoading || loadingSourcesCount > 0) {
                        CircularProgressIndicator(
                            color = GlassColors.AccentCyan,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CloudQueue,
                            contentDescription = null,
                            tint = GlassColors.AccentCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$title (${displayedStreams.size})",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subStatus = buildString {
                            if (loadingSourcesCount > 0) {
                                append("Scanning $loadingSourcesCount source(s)...")
                            } else if (isLoading) {
                                append("Fetching parallel sources...")
                            } else if (groupBySource) {
                                append("Grouped under ${sourceGroups.size} source(s)")
                            } else {
                                append("${sourceGroups.size} source(s) • Quality • Size")
                            }
                            if (failedSources.isNotEmpty()) {
                                append(" • ${failedSources.size} failed")
                            }
                        }
                        Text(
                            text = subStatus,
                            color = if (loadingSourcesCount > 0 || isLoading) GlassColors.AccentCyan else GlassColors.TextTertiary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (sourceGroups.size > 1) {
                        GlassPillButton(
                            onClick = { groupBySource = !groupBySource },
                            containerColor = if (groupBySource) GlassColors.AccentCyan.copy(alpha = 0.22f) else GlassColors.GlassFill,
                            borderColor = if (groupBySource) GlassColors.AccentCyan else GlassColors.GlassBorder,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Layers,
                                    contentDescription = "Group by source",
                                    tint = if (groupBySource) GlassColors.AccentCyan else GlassColors.TextSecondary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (groupBySource) "Grouped" else "By Source",
                                    color = if (groupBySource) Color.White else GlassColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    GlassPillButton(onClick = onRefreshAll) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Sources",
                            tint = GlassColors.TextSecondary,
                            modifier = Modifier.padding(6.dp).size(15.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(GlassColors.GlassFillStrong)
                            .clickable { onToggleExpand() }
                            .padding(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Collapsible Self-Scrolling Body
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Per-Source Filter Bar (shows every Addon/Provider & how many streams are under it)
                    if (sourceGroups.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            item(key = "src_filter_all") {
                                val isAll = activeSourceKey == null
                                GlassPillButton(
                                    onClick = { selectedSourceKey = null },
                                    containerColor = if (isAll) GlassColors.Accent.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                    borderColor = if (isAll) GlassColors.Accent else GlassColors.GlassBorder,
                                ) {
                                    Text(
                                        text = "All (${sortedStreams.size})",
                                        color = if (isAll) Color.White else GlassColors.TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = sourceGroups,
                                key = { idx, grp -> "src_filter_${idx}_${grp.key}" },
                            ) { _, grp ->
                                val isSel = activeSourceKey == grp.key
                                GlassPillButton(
                                    onClick = {
                                        selectedSourceKey = if (isSel) null else grp.key
                                    },
                                    containerColor = if (isSel) GlassColors.AccentCyan.copy(alpha = 0.22f) else GlassColors.GlassFill,
                                    borderColor = if (isSel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Extension,
                                            contentDescription = null,
                                            tint = if (isSel) GlassColors.AccentCyan else GlassColors.TextTertiary,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = "${grp.label} (${grp.streams.size})",
                                            color = if (isSel) Color.White else GlassColors.TextSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when {
                        isLoading && displayedStreams.isEmpty() && failedSources.isEmpty() -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.05f))
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                color = GlassColors.Accent.copy(alpha = 0.7f),
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text = "Waiting for source response...",
                                                color = GlassColors.TextTertiary,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        !isLoading && displayedStreams.isEmpty() && failedSources.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "No playable resources found for this title.",
                                    color = GlassColors.TextSecondary,
                                    fontSize = 12.sp,
                                )
                                AccentPillButton(onClick = onRefreshAll) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Filled.Refresh, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text("Retry All Sources", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = maxListHeight),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                if (groupBySource && activeSourceKey == null && sourceGroups.size > 1) {
                                    sourceGroups.forEachIndexed { grpIdx, grp ->
                                        item(key = "grp_hdr_${grpIdx}_${grp.key}") {
                                            SourceGroupHeaderRow(
                                                sourceName = grp.label,
                                                count = grp.streams.size,
                                            )
                                        }
                                        itemsIndexed(
                                            items = grp.streams,
                                            key = { idx, st -> "rbx_grp_${grpIdx}_${idx}_${st.addonId}_${st.playableUrl}_${st.qualityBadge}" },
                                        ) { _, stream ->
                                            val isSelected = selectedStreamUrl != null && stream.playableUrl == selectedStreamUrl
                                            ResourceStreamRow(
                                                stream = stream,
                                                isSelected = isSelected,
                                                onClick = { onSelectStream(stream) },
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = displayedStreams,
                                        key = { idx, st -> "rbx_${idx}_${st.addonId}_${st.playableUrl}_${st.qualityBadge}" },
                                    ) { _, stream ->
                                        val isSelected = selectedStreamUrl != null && stream.playableUrl == selectedStreamUrl
                                        ResourceStreamRow(
                                            stream = stream,
                                            isSelected = isSelected,
                                            onClick = { onSelectStream(stream) },
                                        )
                                    }
                                }

                                if (failedSources.isNotEmpty()) {
                                    itemsIndexed(
                                        items = failedSources,
                                        key = { idx, st -> "rbx_fail_${idx}_${st.id}" },
                                    ) { _, failed ->
                                        FailedSourceRow(
                                            status = failed,
                                            onRetry = { onRetrySource(failed.id) },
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

@Composable
private fun SourceGroupHeaderRow(
    sourceName: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Filled.Extension,
                contentDescription = null,
                tint = GlassColors.AccentCyan,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = sourceName,
                color = GlassColors.AccentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(PillShape)
                .background(GlassColors.AccentCyan.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = "$count resource${if (count == 1) "" else "s"}",
                color = GlassColors.AccentCyan,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResourceStreamRow(
    stream: ResolvedStream,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        isSelected -> GlassColors.Accent
        stream.isCustomFtp || stream.isEmby -> GlassColors.Gold.copy(alpha = 0.42f)
        stream.preferLibVlc -> GlassColors.AccentCyan.copy(alpha = 0.35f)
        stream.isEmbed -> GlassColors.GlassBorder
        else -> GlassColors.Emerald.copy(alpha = 0.35f)
    }
    val icon = when {
        stream.isCustomFtp || stream.isEmby -> Icons.Filled.FolderZip
        stream.isEmbed -> Icons.Filled.Language
        stream.preferLibVlc -> Icons.Filled.Transform
        else -> Icons.Filled.CloudQueue
    }
    val iconTint = when {
        isSelected -> GlassColors.AccentCyan
        stream.isCustomFtp || stream.isEmby -> GlassColors.Gold
        stream.isEmbed -> GlassColors.TextSecondary
        stream.preferLibVlc -> GlassColors.AccentCyan
        else -> GlassColors.Emerald
    }
    val parentSourceName = stream.addonLabel.ifBlank { stream.addonId.ifBlank { stream.serverLabel } }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 11.dp,
        borderColor = borderColor,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Parent Addon / Source Attribution Row ("Under: <Addon/Provider>")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(PillShape)
                            .background(iconTint.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Extension,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(10.dp),
                        )
                        Text(
                            text = "From: $parentSourceName",
                            color = iconTint,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isSelected) {
                        Row(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(GlassColors.Accent.copy(alpha = 0.28f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(10.dp))
                            Text("Selected", color = GlassColors.AccentCyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                // Stream / Server Name Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(15.dp))
                    Text(
                        text = stream.serverLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StreamTagPill(
                        text = stream.qualityBadge,
                        bg = GlassColors.Accent.copy(alpha = 0.25f),
                        fg = GlassColors.AccentHover,
                    )
                    if (!stream.sizeBadge.isNullOrBlank()) {
                        StreamTagPill(
                            text = stream.sizeBadge,
                            bg = GlassColors.GlassFillStrong,
                            fg = GlassColors.TextSecondary,
                        )
                    }
                    if (!stream.audioBadge.isNullOrBlank()) {
                        StreamTagPill(
                            text = stream.audioBadge,
                            bg = GlassColors.GlassFillStrong,
                            fg = GlassColors.Gold,
                        )
                    }
                    if (stream.languageLabel.isNotBlank() && !stream.languageLabel.equals("Unknown", ignoreCase = true) && !stream.languageLabel.equals("Audio: Unknown", ignoreCase = true)) {
                        StreamTagPill(
                            text = stream.languageLabel,
                            bg = Color(0xFF9333EA).copy(alpha = 0.24f),
                            fg = Color(0xFFD8B4FE),
                        )
                    }
                    StreamTagPill(
                        text = stream.modeBadge,
                        bg = Color.White.copy(alpha = 0.08f),
                        fg = iconTint,
                    )
                }

                if (stream.detailsLine.isNotBlank()) {
                    Text(
                        text = stream.detailsLine,
                        color = GlassColors.TextTertiary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(if (isSelected) GlassColors.Accent else GlassColors.GlassFillStrong)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (isSelected) "Active" else if (stream.isEmbed) "Open" else "Play",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FailedSourceRow(
    status: AddonScanStatus,
    onRetry: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        contentPadding = 10.dp,
        borderColor = GlassColors.Rose.copy(alpha = 0.4f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.ErrorOutline, null, tint = GlassColors.Rose, modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${status.name} failed",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = status.error ?: "Source timed out",
                        color = GlassColors.Rose,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GlassPillButton(
                onClick = onRetry,
                containerColor = GlassColors.Rose.copy(alpha = 0.18f),
                borderColor = GlassColors.Rose.copy(alpha = 0.5f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.Refresh, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text("Retry", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StreamTagPill(
    text: String,
    bg: Color,
    fg: Color,
) {
    Box(
        modifier = Modifier
            .clip(PillShape)
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
