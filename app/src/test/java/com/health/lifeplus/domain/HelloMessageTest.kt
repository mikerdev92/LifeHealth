package com.health.lifeplus.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class HelloMessageTest {
    @Test
    fun helloMessageIsHelloWorld() {
        assertEquals("Hello World", helloMessage())
    }
}
