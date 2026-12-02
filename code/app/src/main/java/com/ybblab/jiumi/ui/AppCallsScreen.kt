// SPDX-FileCopyrightText: 2026 ybblab
// SPDX-License-Identifier: Apache-2.0

package com.ybblab.jiumi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ybblab.jiumi.MonitorController
import com.ybblab.jiumi.R
import com.ybblab.jiumi.data.AppKey
import com.ybblab.jiumi.data.LogEntry
import com.ybblab.jiumi.data.TimelineItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AppCallsScreen(
    controller: MonitorController,
    labels: AppLabels,
    key: AppKey,
    onBack: () -> Unit,
    onOpenLog: (LogEntry) -> Unit
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val groups by produceState<List<ObservedCallGroup>?>(null, key, state.ledger) {
        val calls = controller.observedCalls(key)
        value = withContext(Dispatchers.Default) { groupObservedCalls(calls) }
    }
    var expanded by rememberSaveable(key) { mutableStateOf<String?>(null) }
    SubScreen(stringResource(R.string.section_observed_calls), onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            item(key = "app") {
                ListRow(labels.label(key), leading = { AppIcon(labels, key.pkg, LEADING_SIZE) })
                GroupFooter(stringResource(R.string.observed_calls_scope))
            }
            groups?.let { available ->
                if (available.isEmpty()) item(key = "empty") {
                    EmptyCard(stringResource(R.string.observed_calls_empty))
                }
                available.forEach { group ->
                    val open = expanded == group.id
                    item(key = group.id) {
                        val call = group.records.first().call
                        val provider = call.iface.startsWith(PROVIDER_PREFIX)
                        val target = call.iface.removePrefix(PROVIDER_PREFIX)
                        val method = if (provider) providerOperationName(call.method) else call.method
                        Box(Modifier.padding(top = 12.dp)) {
                            Card {
                                val quantity = group.count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                                val count = pluralStringResource(R.plurals.observed_call_count, quantity, formatCount(group.count))
                                ListRow(
                                    title = stringResource(R.string.observed_call_target, target, method),
                                    subtitle = stringResource(
                                        R.string.observed_call_summary,
                                        count,
                                        shortDateTime(group.last)
                                    ),
                                    onClick = { expanded = if (open) null else group.id }
                                ) {
                                    if (open) TrailingValue(stringResource(R.string.observed_calls_hide)) else Chevron()
                                }
                            }
                        }
                    }
                    if (open) {
                        itemsIndexed(group.records, key = { _, record ->
                            val call = record.call
                            "call|${group.id}|${call.t}|${call.process.orEmpty()}|${call.thread.orEmpty()}"
                        }) { index, record ->
                            val call = record.call
                            CardSlice(first = index == 0, last = index == group.records.lastIndex) {
                                if (index > 0) InsetDivider()
                                ListRow(
                                    title = sessionSpan(call.t, call.end),
                                    subtitle = pluralStringResource(R.plurals.observed_call_count, call.count, formatCount(call.count.toLong())),
                                    onClick = { onOpenLog(LogEntry(key, record)) }
                                ) { Chevron() }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class ObservedCallGroup(
    val id: String,
    val records: List<TimelineItem.CallItem>,
    val count: Long,
    val last: Long
)

internal fun groupObservedCalls(calls: List<TimelineItem.CallItem>): List<ObservedCallGroup> =
    calls.groupBy { it.call.iface to it.call.method }.map { (target, records) ->
        ObservedCallGroup(
            id = "${target.first}|${target.second}",
            records = records.sortedByDescending { it.call.t },
            count = records.sumOf { it.call.count.toLong() },
            last = records.maxOf { it.call.end }
        )
    }.sortedWith(compareByDescending<ObservedCallGroup> { it.last }.thenBy { it.id })
