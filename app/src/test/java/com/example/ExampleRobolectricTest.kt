package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuraPrefsRepository
import com.example.model.ContactRule
import com.example.model.ReplyLogEntry
import com.example.model.TargetApp
import com.example.network.GeminiRestClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches AuraReply AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AuraReply AI", appName)
    }

    @Test
    fun `contact rules json round trip and partial matching work`() {
        val rules = listOf(
            ContactRule(id = "1", contactName = "Mom", instructions = "Reply warmly in Hindi"),
            ContactRule(id = "2", contactName = "Rahul", instructions = "Be casual and brief")
        )
        val encoded = AuraPrefsRepository.serializeContactRulesJson(rules)
        val decoded = AuraPrefsRepository.parseContactRulesJson(encoded)

        assertEquals(2, decoded.size)
        assertEquals("Mom", decoded[0].contactName)

        val matched = AuraPrefsRepository.findMatchingContactRule("Mom (Home)", decoded)
        assertNotNull(matched)
        assertEquals("Mom", matched?.contactName)

        val composite = AuraPrefsRepository.buildCompositeSystemPrompt("Base prompt", matched)
        assertTrue(composite.contains("Reply warmly in Hindi"))
    }

    @Test
    fun `reply logs cap at 30 entries and count today correctly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AuraPrefsRepository.getInstance(context)
        repo.clearReplyLogs()

        val now = System.currentTimeMillis()
        for (i in 1..35) {
            repo.appendReplyLog(
                ReplyLogEntry(
                    senderName = "Contact $i",
                    appPackage = TargetApp.WHATSAPP.packageName,
                    appDisplayName = TargetApp.WHATSAPP.displayName,
                    incomingMessage = "Hello $i",
                    aiReply = "Hi back $i",
                    timestampMillis = now + i
                )
            )
        }

        val logs = repo.replyLogs.value
        assertEquals(AuraPrefsRepository.MAX_LOGS, logs.size)
        assertEquals("Contact 35", logs.first().senderName)
        assertEquals(30, AuraPrefsRepository.countRepliesSentToday(logs, now + 1000))
    }

    @Test
    fun `gemini rest json parsing handles success and error responses`() {
        val successJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "Hey! Abhi meeting mein hoon, thodi der mein call karta hoon." }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val extracted = GeminiRestClient.extractGeneratedText(successJson)
        assertEquals("Hey! Abhi meeting mein hoon, thodi der mein call karta hoon.", extracted)

        val errorJson = """
            {
              "error": {
                "code": 400,
                "message": "API key not valid."
              }
            }
        """.trimIndent()
        val parsedErr = GeminiRestClient.extractApiErrorMessage(errorJson, 400)
        assertEquals("HTTP 400: API key not valid.", parsedErr)

        assertNull(GeminiRestClient.extractGeneratedText("{}"))
    }
}
