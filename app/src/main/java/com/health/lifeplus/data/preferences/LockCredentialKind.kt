package com.health.lifeplus.data.preferences

enum class LockCredentialKind {
    PIN,
    PATTERN,
    ;

    companion object {
        fun fromStored(value: String?): LockCredentialKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PIN
    }
}