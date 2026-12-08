package com.health.lifeplus.domain.model

enum class ItemType {
    QUANTITY,
    COUNT,
    DURATION,
    EVENT,
    SELECTION,
}

enum class Aggregation {
    SUM,
    LATEST,
}

enum class GoalType {
    MINIMUM,
    MAXIMUM,
    RANGE,
    NONE,
}

enum class UndoKind {
    ENTRY,
    EDIT,
    DELETE,
    NOTE,
}
