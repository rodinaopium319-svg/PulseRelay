package com.example

import com.example.data.model.ScriptParser
import com.example.data.network.BackendClient
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun `script parser splits multiline and inline sentences accurately`() {
    val input = "Hello everyone.\nHow are you today? Welcome back.\n\nLet's get started."
    val result = ScriptParser.parseSentences(input)
    assertEquals(
      listOf(
        "Hello everyone.",
        "How are you today?",
        "Welcome back.",
        "Let's get started.",
      ),
      result,
    )
  }

  @Test
  fun `applySuffix appends optional suffix cleanly`() {
    assertEquals("Hello everyone. 🔥", ScriptParser.applySuffix("Hello everyone.", "🔥"))
    assertEquals("Hello everyone.", ScriptParser.applySuffix("Hello everyone.", "   "))
  }

  @Test
  fun `backend client builds wss and ws urls cleanly`() {
    assertEquals(
      "wss://api.pulserelay.io/ws",
      BackendClient.buildWebSocketUrl("https://api.pulserelay.io/"),
    )
    assertEquals(
      "ws://10.0.2.2:8080/ws",
      BackendClient.buildWebSocketUrl("http://10.0.2.2:8080"),
    )
  }
}
