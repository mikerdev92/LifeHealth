package com.health.lifeplus.security

fun patternPayload(dots: List<Int>): String = "pattern:${dots.joinToString("-")}"

fun PinManager.signPattern(dots: List<Int>): String = signPin(patternPayload(dots))

fun PinManager.verifyPattern(dots: List<Int>, storedSignature: String): Boolean =
    verifyPin(patternPayload(dots), storedSignature)