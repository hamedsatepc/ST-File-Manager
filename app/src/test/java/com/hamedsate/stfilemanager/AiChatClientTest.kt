package com.hamedsate.stfilemanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AiChatClientTest {
    @Test
    fun appendsChatCompletionsPathToVersionedBaseUrl() {
        assertEquals(
            "https://example.com/v1/chat/completions",
            AiChatClient.validateEndpoint("https://example.com/v1/")
        )
    }

    @Test
    fun acceptsFullChatCompletionsEndpoint() {
        assertEquals(
            "https://example.com/v1/chat/completions",
            AiChatClient.validateEndpoint("https://example.com/v1/chat/completions")
        )
    }

    @Test
    fun rejectsInsecureHttpEndpoint() {
        assertThrows(IllegalArgumentException::class.java) {
            AiChatClient.validateEndpoint("http://example.com/v1")
        }
    }
}
