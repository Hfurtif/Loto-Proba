package com.lotoproba.app.data.network

import com.lotoproba.app.data.model.LotoDraw

data class InvalidLineReport(
    val lineNumber: Int,
    val rawText: String,
    val reason: String
)

data class ImportReport(
    val totalProcessed: Int,
    val validCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int,
    val invalidLines: List<InvalidLineReport>,
    val parsedDraws: List<LotoDraw>
)

data class SourceTestResult(
    val isSuccess: Boolean,
    val previewDraws: List<LotoDraw> = emptyList(),
    val validCount: Int = 0,
    val duplicateCount: Int = 0,
    val invalidCount: Int = 0,
    val message: String = ""
)
