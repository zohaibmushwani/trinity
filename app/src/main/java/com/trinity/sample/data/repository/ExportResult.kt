package com.trinity.sample.data.repository

data class ExportResult(
    val outputPath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val savedToGallery: Boolean,
    val warnings: List<String> = emptyList()
)
