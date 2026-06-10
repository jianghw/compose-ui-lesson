package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

@Serializable
data class TrafficStats(
    val appId: String,
    val appName: String,
    val totalRequests: Long,
    val totalUploadBytes: Long,
    val totalDownloadBytes: Long,
    val statsByHost: Map<String, HostStats> = emptyMap(),
    val periodStart: Long,
    val periodEnd: Long,
)

@Serializable
data class HostStats(
    val host: String,
    val requestCount: Long,
    val uploadBytes: Long,
    val downloadBytes: Long,
)
