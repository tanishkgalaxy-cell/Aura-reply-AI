package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.data.AuraPrefsRepository
import com.example.model.ReplyLogEntry
import com.example.model.TargetApp
import com.example.network.GeminiRestClient
import com.example.network.GeminiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

object NotificationPermissionHelper {

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false

        val expectedComponent = ComponentName(context, AutoReplyNotificationService::class.java)
        val flattened = expectedComponent.flattenToString()
        val shortFlattened = expectedComponent.flattenToShortString()

        return enabledListeners
            .split(':')
            .map { it.trim() }
            .any { entry ->
                entry.equals(flattened, ignoreCase = true) ||
                    entry.equals(shortFlattened, ignoreCase = true) ||
                    entry.contains(context.packageName, ignoreCase = true)
            }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

/**
 * Thread-safe deduplication & anti-loop guard ensuring AuraReply AI never spams
 * or responds to its own auto-replies or stacked notification updates.
 */
internal class ReplyDeduplicator(
    private val duplicateCooldownMs: Long = 5_000L,
    private val ownReplySuppressionMs: Long = 15_000L
) {
    private val recentMessageTimestamps = ConcurrentHashMap<String, Long>()
    private val recentSentReplies = ConcurrentHashMap<String, Long>()
    private val inFlightKeys = ConcurrentHashMap<String, Long>()

    fun shouldProcess(
        packageName: String,
        senderName: String,
        messageText: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        pruneExpired(nowMs)

        val normalizedSender = senderName.trim().lowercase()
        val normalizedMsg = messageText.trim().lowercase()
        if (normalizedSender.isEmpty() || normalizedMsg.isEmpty()) return false

        // Prevent replying to a notification echo of our own recently sent text.
        val ownKey = "$packageName|$normalizedSender|$normalizedMsg"
        val sentAt = recentSentReplies[ownKey]
        if (sentAt != null && (nowMs - sentAt) < ownReplySuppressionMs) {
            return false
        }

        // Prevent duplicate processing for the same sender + message within the cooldown window.
        val dedupeKey = "$packageName|$normalizedSender|$normalizedMsg"
        val lastProcessed = recentMessageTimestamps[dedupeKey]
        if (lastProcessed != null && (nowMs - lastProcessed) < duplicateCooldownMs) {
            return false
        }

        // Prevent concurrent duplicate jobs for the same sender while a reply is already in flight.
        val senderKey = "$packageName|$normalizedSender"
        val inFlightSince = inFlightKeys[senderKey]
        if (inFlightSince != null && (nowMs - inFlightSince) < ownReplySuppressionMs) {
            return false
        }

        recentMessageTimestamps[dedupeKey] = nowMs
        inFlightKeys[senderKey] = nowMs
        return true
    }

    fun markCompleted(
        packageName: String,
        senderName: String,
        sentReplyText: String?,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val normalizedSender = senderName.trim().lowercase()
        val senderKey = "$packageName|$normalizedSender"
        inFlightKeys.remove(senderKey)

        if (!sentReplyText.isNullOrBlank()) {
            val ownKey = "$packageName|$normalizedSender|${sentReplyText.trim().lowercase()}"
            recentSentReplies[ownKey] = nowMs
        }
    }

    private fun pruneExpired(nowMs: Long) {
        recentMessageTimestamps.entries.removeIf { nowMs - it.value > duplicateCooldownMs * 6 }
        recentSentReplies.entries.removeIf { nowMs - it.value > ownReplySuppressionMs * 2 }
        inFlightKeys.entries.removeIf { nowMs - it.value > ownReplySuppressionMs * 2 }
    }
}

class AutoReplyNotificationService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deduplicator = ReplyDeduplicator()
    private lateinit var repository: AuraPrefsRepository

    override fun onCreate() {
        super.onCreate()
        repository = AuraPrefsRepository.getInstance(applicationContext)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        val settings = repository.getCurrentSettings()
        if (!settings.isMasterEnabled) return
        if (settings.apiKey.isBlank()) return

        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return
        if (!settings.enabledPackages.contains(pkg)) return

        val notification = sbn.notification ?: return

        // Ignore ongoing notifications (calls, active voice notes, background status) and group summaries.
        if (sbn.isOngoing) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Ignore group chats when configured.
        if (settings.ignoreGroupChats && isGroupChatNotification(notification)) {
            return
        }

        // Safely extract inline reply Action + RemoteInput.
        val replyCapability = extractReplyAction(notification) ?: return

        // Extract sender and message content cleanly.
        val (senderName, incomingMessage) = extractSenderAndMessage(notification) ?: return
        if (senderName.equals("You", ignoreCase = true)) return

        // Anti-loop & deduplication guard (5s per-sender duplicate cooldown + own-reply suppression).
        if (!deduplicator.shouldProcess(pkg, senderName, incomingMessage)) {
            return
        }

        val targetApp = TargetApp.fromPackage(pkg)
        val appDisplayName = targetApp?.displayName ?: pkg
        val rules = repository.getCurrentContactRules()
        val matchedRule = AuraPrefsRepository.findMatchingContactRule(senderName, rules)
        val systemPrompt = AuraPrefsRepository.buildCompositeSystemPrompt(
            basePersona = settings.basePersonaPrompt,
            matchedRule = matchedRule
        )
        val configuredDelayMs = settings.replyDelaySeconds.coerceIn(1, 10) * 1_000L

        serviceScope.launch {
            var sentText: String? = null
            try {
                val requestStartMs = System.currentTimeMillis()
                val result = GeminiRestClient.generateReply(
                    apiKey = settings.apiKey,
                    modelName = settings.modelName,
                    systemPrompt = systemPrompt,
                    senderName = senderName,
                    incomingMessage = incomingMessage,
                    appName = appDisplayName
                )

                when (result) {
                    is GeminiResult.Success -> {
                        val replyText = result.text.trim()
                        if (replyText.isNotEmpty()) {
                            val elapsedMs = System.currentTimeMillis() - requestStartMs
                            val remainingDelayMs = (configuredDelayMs - elapsedMs).coerceAtLeast(350L)
                            delay(remainingDelayMs)

                            // Re-verify master switch right before sending in case user paused mid-flight.
                            if (!repository.getCurrentSettings().isMasterEnabled) return@launch

                            val dispatched = sendInlineReply(replyCapability, replyText)
                            if (dispatched) {
                                sentText = replyText
                                repository.appendReplyLog(
                                    ReplyLogEntry(
                                        senderName = senderName,
                                        appPackage = pkg,
                                        appDisplayName = appDisplayName,
                                        incomingMessage = incomingMessage,
                                        aiReply = replyText,
                                        timestampMillis = System.currentTimeMillis(),
                                        matchedRuleName = matchedRule?.contactName,
                                        isSimulated = false
                                    )
                                )
                            }
                        }
                    }

                    is GeminiResult.Failure -> {
                        Log.w(TAG, "Gemini auto-reply skipped: ${result.errorMessage}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Auto-reply pipeline failed", e)
            } finally {
                deduplicator.markCompleted(pkg, senderName, sentText)
            }
        }
    }

    private fun isGroupChatNotification(notification: Notification): Boolean {
        val extras = notification.extras ?: return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) {
                return true
            }
        }

        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.toString()?.trim()
        if (!conversationTitle.isNullOrEmpty()) {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            if (title != null && !title.equals(conversationTitle, ignoreCase = true)) {
                return true
            }
        }

        // Common WhatsApp/Telegram format for group messages: "Group Name: Sender" or "Group Name (3 messages): Sender"
        val titleText = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        if (titleText.contains(": ")) {
            return true
        }

        return false
    }

    private data class ReplyActionCapability(
        val pendingIntent: PendingIntent,
        val remoteInput: RemoteInput,
        val allRemoteInputs: Array<RemoteInput>
    )

    private fun extractReplyAction(notification: Notification): ReplyActionCapability? {
        notification.actions?.forEach { action ->
            val pendingIntent = action.actionIntent ?: return@forEach
            val inputs = action.remoteInputs
            if (!inputs.isNullOrEmpty()) {
                val primaryInput = inputs.firstOrNull { it.allowFreeFormInput } ?: inputs.first()
                return ReplyActionCapability(
                    pendingIntent = pendingIntent,
                    remoteInput = primaryInput,
                    allRemoteInputs = inputs
                )
            }
        }

        // Fallback to WearableExtender actions for apps that expose reply actions there.
        val wearableActions = NotificationCompat.WearableExtender(notification).actions
        for (action in wearableActions) {
            val pendingIntent = action.actionIntent ?: continue
            val compatInputs = action.remoteInputs ?: continue
            if (compatInputs.isNotEmpty()) {
                val converted = compatInputs.map { ci ->
                    RemoteInput.Builder(ci.resultKey)
                        .setLabel(ci.label)
                        .setAllowFreeFormInput(ci.allowFreeFormInput)
                        .build()
                }.toTypedArray()
                return ReplyActionCapability(
                    pendingIntent = pendingIntent,
                    remoteInput = converted.first(),
                    allRemoteInputs = converted
                )
            }
        }

        return null
    }

    private fun extractSenderAndMessage(notification: Notification): Pair<String, String>? {
        val extras = notification.extras ?: return null

        // Prefer MessagingStyle last message when available for accurate sender & body.
        val messagingStyle = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)
        val latestStyleMessage = messagingStyle?.messages?.lastOrNull()
        if (latestStyleMessage != null) {
            val styleSender = latestStyleMessage.person?.name?.toString()?.trim()
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            val styleBody = latestStyleMessage.text?.toString()?.trim()
            if (!styleSender.isNullOrEmpty() && !styleBody.isNullOrEmpty()) {
                return styleSender to styleBody
            }
        }

        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: return null
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val body = bigText?.takeIf { it.isNotEmpty() } ?: text?.takeIf { it.isNotEmpty() }
            ?: return null

        return sender to body
    }

    private fun sendInlineReply(capability: ReplyActionCapability, replyText: String): Boolean {
        return try {
            val replyIntent = Intent()
            val resultsBundle = Bundle().apply {
                putCharSequence(capability.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(capability.allRemoteInputs, replyIntent, resultsBundle)
            capability.pendingIntent.send(applicationContext, 0, replyIntent)
            true
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "PendingIntent canceled before reply could be sent", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch inline reply", e)
            false
        }
    }

    companion object {
        private const val TAG = "AuraReplyService"
    }
}
