// SPDX-FileCopyrightText: 2026 ybblab
// SPDX-License-Identifier: Apache-2.0

package com.ybblab.jiumi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ybblab.jiumi.R
import com.ybblab.jiumi.data.AppDetail
import com.ybblab.jiumi.data.Destination
import com.ybblab.jiumi.data.Wakeups
import com.ybblab.jiumi.ui.icons.JiumiIcons
import com.ybblab.jiumi.ui.theme.AppIconSize
import com.ybblab.jiumi.ui.theme.StatusWarning

@Composable
internal fun AppCategories(
    detail: AppDetail,
    wakeups: Wakeups?,
    expandedCategory: String?,
    wakeExpanded: Boolean,
    onToggleCategory: (String) -> Unit,
    onToggleWake: () -> Unit,
    onOpenTimeline: (String) -> Unit
) {
    val observed = remember(detail) { detail.summaries.associateBy { it.category } }
    val system = remember(detail) { detail.systemCounts.associateBy { it.category } }
    val categories = remember(observed, system) { observed.keys + system.keys }
    Column(Modifier.padding(top = 8.dp)) {
        if (categories.isEmpty() && wakeups == null) {
            EmptyCard(stringResource(R.string.timeline_empty))
            return@Column
        }
        Card {
            categories.forEachIndexed { index, id ->
                val summary = observed[id]
                val counts = system[id]
                val expanded = expandedCategory == id
                val title = if (counts?.vendor == true) stringResource(R.string.vendor_op, id.removePrefix("vendor:"))
                    else categoryName(id)
                val subtitle = if (summary == null) stringResource(R.string.app_monitor_system_counts) else {
                    listOfNotNull(
                        stringResource(R.string.app_monitor_observed),
                        summary.unattended.takeIf { it > 0 }?.let {
                            stringResource(R.string.summary_unattended, formatCount(it.toLong()))
                        },
                        summary.denied.takeIf { it > 0 }?.let {
                            stringResource(R.string.summary_denied, formatCount(it.toLong()))
                        }
                    ).joinToString(" · ")
                }
                val icon = if (counts?.vendor == true) JiumiIcons.Info
                    else groupIcon(detail.groupOf[id]?.let(detail.groupIcons::get).orEmpty())
                if (index > 0) InsetDivider()
                ListRow(title, subtitle = subtitle,
                    subtitleColor = if (!detail.routine && summary != null && (summary.unattended > 0 || summary.denied > 0))
                        StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                    leading = { IconTile(icon) }, onClick = { onToggleCategory(id) }) {
                    summary?.let { TrailingValue(monitorCount(it.count.toLong())) }
                    MonitorChevron(expanded)
                }
                if (expanded) {
                    Column(Modifier.padding(start = 60.dp, end = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categoryDescription(id)?.takeUnless { counts?.vendor == true }?.let { MonitorNote(it) }
                        if (counts != null) {
                            Text(stringResource(R.string.app_monitor_system_counts), style = MaterialTheme.typography.labelMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MonitorStat(stringResource(R.string.app_monitor_foreground), formatCount(counts.fg), Modifier.weight(1f))
                                MonitorStat(stringResource(R.string.filter_background), formatCount(counts.bg), Modifier.weight(1f))
                                MonitorStat(stringResource(R.string.app_monitor_refused), formatCount(counts.rejected), Modifier.weight(1f))
                            }
                            MonitorNote(stringResource(R.string.app_monitor_counts_note))
                        }
                        if (summary != null) {
                            MonitorNote(stringResource(R.string.recent_at, shortTime(summary.last)))
                            ActionText(stringResource(R.string.app_monitor_view_timeline)) { onOpenTimeline(id) }
                        }
                    }
                }
            }
            if (wakeups != null) {
                if (categories.isNotEmpty()) InsetDivider()
                ListRow(stringResource(R.string.section_wakeups),
                    subtitle = stringResource(R.string.app_monitor_wakeups_scope),
                    leading = { IconTile(JiumiIcons.Alarm) }, onClick = onToggleWake) {
                    TrailingValue(monitorCount(wakeups.total))
                    MonitorChevron(wakeExpanded)
                }
                if (wakeExpanded) {
                    Column(Modifier.padding(start = 60.dp, end = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorNote(stringResource(R.string.wakeups_since_boot, formatDuration(wakeups.sinceBootMs)))
                        MonitorNote(stringResource(R.string.wakeups_note))
                        wakeups.receivers.forEach { receiver ->
                            Text(receiver.name, style = MaterialTheme.typography.bodyMedium)
                            MonitorNote(stringResource(R.string.wakeup_receiver_row, formatCount(receiver.wakes),
                                stringResource(R.string.recent_at, shortTime(receiver.lastAt))))
                        }
                    }
                }
            }
        }
    }
}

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
private fun MonitorChevron(expanded: Boolean) {
    Icon(if (expanded) JiumiIcons.ChevronUp else JiumiIcons.ChevronDown, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(AppIconSize.Inline))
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
