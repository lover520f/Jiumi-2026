// SPDX-FileCopyrightText: 2026 ybblab
// SPDX-License-Identifier: Apache-2.0

package com.ybblab.jiumi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ybblab.jiumi.R
import com.ybblab.jiumi.data.AppDetail
import com.ybblab.jiumi.data.BehaviorSummary
import com.ybblab.jiumi.data.SystemCount
import com.ybblab.jiumi.data.Destination
import com.ybblab.jiumi.data.Wakeups
import com.ybblab.jiumi.ui.icons.JiumiIcons

@Composable
internal fun AppCategories(detail: AppDetail, wakeups: Wakeups?, onOpenTimeline: (String) -> Unit) {
    val observed = remember(detail) { detail.summaries.associateBy { it.category } }
    val system = remember(detail) { detail.systemCounts.associateBy { it.category } }
    val categories = remember(observed, system) { observed.keys + system.keys }
    var selection by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.padding(top = 8.dp)) {
        if (categories.isEmpty() && wakeups == null) {
            EmptyCard(stringResource(R.string.timeline_empty))
            return@Column
        }
        Card {
            categories.forEachIndexed { index, id ->
                if (index > 0) InsetDivider()
                val observedCount = observed[id]
                val systemCount = system[id]
                val background = observedCount?.unattended?.toLong() ?: systemCount?.bg ?: 0
                val total = observedCount?.count?.toLong() ?: systemCount?.let { it.fg + it.bg } ?: 0
                val refused = observedCount?.denied?.toLong() ?: systemCount?.rejected ?: 0
                val subtitle = listOfNotNull(
                    if (observedCount == null) stringResource(R.string.app_monitor_android) else null,
                    background.takeIf { it > 0 }?.let {
                        stringResource(R.string.app_monitor_background_count, formatCount(it))
                    },
                    if (observedCount != null && refused > 0) {
                        stringResource(R.string.app_monitor_refused_count, formatCount(refused))
                    } else null
                ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
                val icon = when {
                    systemCount?.vendor == true -> JiumiIcons.Info
                    id == "microphone" -> JiumiIcons.Microphone
                    else -> groupIcon(detail.groupOf[id]?.let(detail.groupIcons::get).orEmpty())
                }
                val count = if (total == 0L) stringResource(R.string.app_monitor_refused_count, formatCount(refused))
                    else monitorCount(total)
                AppCategoryRow(categoryTitle(id, systemCount), subtitle, icon, count) { selection = id }
            }
            if (wakeups != null) {
                if (categories.isNotEmpty()) InsetDivider()
                AppCategoryRow(stringResource(R.string.section_wakeups),
                    stringResource(R.string.app_monitor_wakeups_scope), JiumiIcons.Alarm, monitorCount(wakeups.total)) {
                    selection = DEVICE_WAKEUPS
                }
            }
        }
    }

    selection?.let { id ->
        if (id == DEVICE_WAKEUPS && wakeups != null) {
            AppCategoryDetail(stringResource(R.string.section_wakeups), onDismiss = { selection = null }) {
                item { ListRow(monitorCount(wakeups.total), subtitle = stringResource(R.string.app_monitor_wakeups_scope)) }
                item {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorNote(stringResource(R.string.wakeups_since_boot, formatDuration(wakeups.sinceBootMs)))
                        MonitorNote(stringResource(R.string.wakeups_note))
                    }
                }
                itemsIndexed(wakeups.receivers) { _, receiver ->
                    InsetDivider(start = 16.dp)
                    ListRow(receiver.name, subtitle = stringResource(R.string.recent_at, shortTime(receiver.lastAt))) {
                        TrailingValue(monitorCount(receiver.wakes))
                    }
                }
            }
        } else if (id in categories) {
            val observedCount = observed[id]
            val systemCount = system[id]
            AppCategoryDetail(categoryTitle(id, systemCount), onDismiss = { selection = null }) {
                if (observedCount != null) item {
                    ObservedCategoryCounts(observedCount, detail.routine) {
                        selection = null
                        onOpenTimeline(id)
                    }
                }
                if (systemCount != null) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.app_monitor_system_counts), style = MaterialTheme.typography.titleSmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonitorStat(stringResource(R.string.app_monitor_foreground), formatCount(systemCount.fg), Modifier.weight(1f))
                            MonitorStat(stringResource(R.string.filter_background), formatCount(systemCount.bg), Modifier.weight(1f))
                            MonitorStat(stringResource(R.string.app_monitor_refused), formatCount(systemCount.rejected), Modifier.weight(1f))
                        }
                        MonitorNote(stringResource(R.string.app_monitor_counts_note))
                    }
                }
                if (systemCount?.vendor != true) item {
                    categoryDescription(id)?.let { description ->
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { MonitorNote(description) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppCategoryRow(title: String, subtitle: String?, icon: ImageVector, count: String, onClick: () -> Unit) {
    // A title alone gets the same row height as a title with a short subtitle.
    ListRow(title, subtitle = subtitle, leading = { IconTile(icon) }, onClick = onClick, minHeight = 58.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(count, modifier = Modifier.widthIn(max = 112.dp).padding(start = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End)
            Chevron()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppCategoryDetail(title: String, onDismiss: () -> Unit, content: LazyListScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
            item {
                Text(title, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun ObservedCategoryCounts(summary: BehaviorSummary, routine: Boolean, onOpenTimeline: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.app_monitor_observed), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonitorStat(stringResource(R.string.app_monitor_total), formatCount(summary.count.toLong()), Modifier.weight(1f))
            if (!routine) MonitorStat(stringResource(R.string.filter_background), formatCount(summary.unattended.toLong()), Modifier.weight(1f))
            MonitorStat(stringResource(R.string.app_monitor_refused), formatCount(summary.denied.toLong()), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            MonitorNote(stringResource(R.string.recent_at, shortTime(summary.last)))
            TextButton(onClick = onOpenTimeline) { Text(stringResource(R.string.app_monitor_view_timeline)) }
        }
    }
}

@Composable
private fun categoryTitle(id: String, counts: SystemCount?): String =
    if (counts?.vendor == true) stringResource(R.string.vendor_op, id.removePrefix("vendor:")) else categoryName(id)

private const val DEVICE_WAKEUPS = "device-wakeups"

internal fun LazyListScope.appNetworkItems(
    detail: AppDetail,
    uid: Int,
    showAll: Boolean,
    onShowAll: () -> Unit,
    onOpenDestination: (Destination) -> Unit
) {
    val traffic = detail.traffic?.takeIf { it.total > 0 }
    val destinations = detail.destinations
    val lookups = detail.lookedUpOnly
    if (traffic == null && destinations.isEmpty() && lookups.isEmpty()) {
        item(key = "app-network-empty") {
            Column(Modifier.padding(top = 8.dp)) { EmptyCard(stringResource(R.string.timeline_empty)) }
        }
        return
    }
    if (traffic != null) item(key = "app-network-traffic") {
        Column(Modifier.padding(top = 8.dp)) {
            Card {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MonitorStat(stringResource(R.string.key_sent), formatBytes(traffic.tx), Modifier.weight(1f))
                    MonitorStat(stringResource(R.string.app_monitor_download), formatBytes(traffic.rx), Modifier.weight(1f))
                }
            }
        }
    }
    val shownDestinations = if (showAll) destinations else destinations.take(DESTINATIONS_SHOWN)
    val shownLookups = if (showAll) lookups else lookups.take(DESTINATIONS_SHOWN)
    if (shownDestinations.isNotEmpty()) {
        item(key = "app-network-destinations") {
            GroupTitle(stringResource(R.string.app_monitor_destinations), Modifier.padding(top = 16.dp))
        }
        itemsIndexed(shownDestinations, key = { _, destination -> "app-destination-${destination.label}" }) { index, d ->
            CardSlice(first = index == 0, last = index == shownDestinations.lastIndex) {
                if (index > 0) InsetDivider(start = TIME_COLUMN_WIDTH + 24.dp)
                AppNetworkRow(destinationLabel(d.label), d.last, buildList {
                    add(pluralStringResource(R.plurals.dest_conversations, d.conversations, formatCount(d.conversations.toLong())))
                    if (d.lookups > 0) add(pluralStringResource(R.plurals.domain_lookups, d.lookups, formatCount(d.lookups.toLong())))
                    d.sent?.takeIf { it > 0 }?.let { add(stringResource(R.string.uploaded, formatBytes(it))) }
                }.joinToString(" · "), onClick = { onOpenDestination(d) })
            }
        }
    }
    if (shownLookups.isNotEmpty()) {
        item(key = "app-network-lookups") {
            GroupTitle(stringResource(R.string.app_monitor_dns_only), Modifier.padding(top = 16.dp))
        }
        itemsIndexed(shownLookups, key = { _, lookup -> "app-lookup-${lookup.domain}" }) { index, d ->
            CardSlice(first = index == 0, last = index == shownLookups.lastIndex) {
                if (index > 0) InsetDivider(start = TIME_COLUMN_WIDTH + 24.dp)
                val subtitle = listOfNotNull(
                    pluralStringResource(R.plurals.domain_lookups, d.lookups, formatCount(d.lookups.toLong())),
                    if (d.found) null else stringResource(R.string.domain_not_found)
                ).joinToString(" · ")
                AppNetworkRow(d.domain, d.last, subtitle)
            }
        }
    }
    val total = destinations.size + lookups.size
    if (shownDestinations.size + shownLookups.size < total) item(key = "app-network-show-all") {
        Row(Modifier.padding(top = 8.dp)) {
            ActionText(stringResource(R.string.show_all_destinations, formatCount(total.toLong())), onClick = onShowAll)
        }
    }
    if (detail.sharedUid.isNotEmpty()) item(key = "app-network-shared") {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            MonitorNote(stringResource(R.string.shared_uid_note, formatCount(detail.sharedUid.size.toLong()),
                uid.toString(), detail.sharedUid.joinToString(stringResource(R.string.list_separator))))
        }
    }
}

@Composable
private fun AppNetworkRow(title: String, last: Long, subtitle: String, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeColumn(last)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            MonitorNote(subtitle)
        }
        if (onClick != null) Chevron()
    }
}

@Composable
private fun MonitorStat(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MonitorNote(label)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MonitorNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun monitorCount(value: Long): String =
    pluralStringResource(R.plurals.times_count, value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), formatCount(value))

private const val DESTINATIONS_SHOWN = 8
