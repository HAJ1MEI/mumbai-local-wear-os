package com.example.mumbailocalwo.domain

import com.example.mumbailocalwo.data.model.Train

enum class TrainFilter(val label: String) {
    FAST("Fast"),
    SLOW("Slow"),
    AC("AC");

    /** Fast includes semi-fast and express. AC trains count as fast or slow too. */
    fun matches(train: Train): Boolean = when (this) {
        FAST -> train.isFast
        SLOW -> train.trainType == "SLOW"
        AC -> train.isAC
    }
}
