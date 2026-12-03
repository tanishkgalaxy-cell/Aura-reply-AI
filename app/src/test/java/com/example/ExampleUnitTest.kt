package com.example

import com.example.data.AuraPrefsRepository
import com.example.model.ContactRule
import com.example.model.ReplyLogEntry
import com.example.model.TargetApp
import com.example.service.ReplyDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `deduplicator blocks rapid duplicates and own replies`() {
        val deduplicator = ReplyDeduplicator(
            duplicateCooldownMs = 5_000L,
            ownReplySuppressionMs = 15_000L
        )
        val t0 = 100_000L

        assertTrue(deduplicator.shouldProcess("com.whatsapp", "Rahul", "Hey free?", nowMs = t0))
        // Duplicate while in flight or within 5s cooldown must be rejected.
        assertFalse(deduplicator.shouldProcess("com.whatsapp", "Rahul", "Hey free?", nowMs = t0 + 1_000L))

        deduplicator.markCompleted(
            packageName = "com.whatsapp",
            senderName = "Rahul",
            sentReplyText = "Busy right now, text you soon!",
            nowMs = t0 + 2_000L
        )

        // Echo of our own sent reply must be suppressed.
        assertFalse(
            deduplicator.shouldProcess(
                "com.whatsapp",
                "Rahul",
                "Busy right now, text you soon!",
                nowMs = t0 + 3_000L
            )
        )

        // A genuinely new incoming message after completion should be allowed.
        assertTrue(deduplicator.shouldProcess("com.whatsapp", "Rahul", "Okay cool!", nowMs = t0 + 3_500L))
    }

    @Test
    fun `contact rule matcher prefers exact and partial case insensitive matches`() {
        val rules = listOf(
            ContactRule(id = "1", contactName = "Mom", instructions = "Reply warmly in Hindi"),
            ContactRule(id = "2", contactName = "Rahul Sharma", instructions = "Keep it casual")
        )

        val matchedMom = AuraPrefsRepository.findMatchingContactRule("mom (home)", rules)
        assertNotNull(matchedMom)
        assertEquals("Mom", matchedMom?.contactName)

        val matchedRahul = AuraPrefsRepository.findMatchingContactRule("rahul", rules)
        assertNotNull(matchedRahul)
        assertEquals("Rahul Sharma", matchedRahul?.contactName)

        assertNull(AuraPrefsRepository.findMatchingContactRule("Unknown Caller", rules))

        val prompt = AuraPrefsRepository.buildCompositeSystemPrompt("Base persona", matchedMom)
        assertTrue(prompt.contains("Base persona"))
        assertTrue(prompt.contains("Reply warmly in Hindi"))
    }

    @Test
    fun `replies sent today counts only logs from current day`() {
        val now = System.currentTimeMillis()
        val twoDaysAgo = now - (48L * 60L * 60L * 1000L)

        val logs = listOf(
            ReplyLogEntry(
                senderName = "Mom",
                appPackage = TargetApp.WHATSAPP.packageName,
                appDisplayName = TargetApp.WHATSAPP.displayName,
                incomingMessage = "Reached?",
                aiReply = "Yes just reached!",
                timestampMillis = now
            ),
            ReplyLogEntry(
                senderName = "Rahul",
                appPackage = TargetApp.TELEGRAM.packageName,
                appDisplayName = TargetApp.TELEGRAM.displayName,
                incomingMessage = "Old message",
                aiReply = "Old reply",
                timestampMillis = twoDaysAgo
            )
        )

        assertEquals(1, AuraPrefsRepository.countRepliesSentToday(logs, now))
    }
}
