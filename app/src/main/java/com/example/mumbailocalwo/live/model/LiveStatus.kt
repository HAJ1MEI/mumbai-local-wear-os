package com.example.mumbailocalwo.live.model

enum class LiveKind { AT, BETWEEN, REACHING, CROSSED, ON_TIME, CANCELLED, UNKNOWN }

/** A live report for one train. */
data class LiveStatus(
    val raw: String,
    val kind: LiveKind,
    val location: String?,
    val delayMinutes: Int?,
    val lessAccurate: Boolean,
) {
    val isCancelled: Boolean get() = kind == LiveKind.CANCELLED

    /** Reports such as "Short terminate at Thane". */
    val isCutShort: Boolean get() = raw.contains("short ", ignoreCase = true)

    /** "On time", "5 min late", or null when the report has no delay. */
    val delayText: String?
        get() = when {
            isCancelled -> "Cancellation reported"
            delayMinutes == null -> null
            delayMinutes == 0 -> "On time"
            delayMinutes < 0 -> "${-delayMinutes} min early"
            else -> (if (lessAccurate) "~" else "") + "$delayMinutes min late"
        }

    /** "at Diva", "Thane – Diva", or null when the report has no location. */
    val locationText: String?
        get() = when {
            location.isNullOrBlank() -> null
            kind == LiveKind.BETWEEN -> location.replace(" - ", " – ")
            kind == LiveKind.REACHING -> "near $location"
            kind == LiveKind.CROSSED -> "past $location"
            else -> "at $location"
        }

    val summary: String
        get() = listOfNotNull(delayText, locationText).joinToString(" · ")
            .replaceFirstChar { it.uppercase() }
            .ifEmpty { raw }
}

/** Live report for a single train, with crowd details. */
data class SingleTrainLiveInfo(
    val trainNumber: String,
    val message: String?,
    val station: String?,
    val delayMinutes: Int?,
    val isAccurate: Boolean,
    val passengerCount: Int,
    val cancellationReports: Int,
    val isMoving: Boolean,
    val lastUpdateEpochMillis: Long,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)
