package com.splitandmerge.mkvslice.engine.impl

import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.ProgressParser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class ProcessFfmpegEngine @Inject constructor() : FfmpegEngine {

    private val activeSessions = ConcurrentHashMap<String, Long>() // token -> FFmpeg session id

    override suspend fun version(): String = suspendCancellableCoroutine { cont ->
        FFmpegKit.executeAsync("-version") { session ->
            val out = session.allLogsAsString?.trim() ?: "unknown"
            cont.resume(out.lineSequence().firstOrNull()?.trim() ?: "unknown")
        }
    }

    override fun execute(args: List<String>): Flow<EngineEvent> = callbackFlow {
        val token = UUID.randomUUID().toString()
        trySend(EngineEvent.Started(token))

        Timber.tag("ENGINE").d("start token=%s args=%s", token, args)

        val isOver = AtomicBoolean(false)
        val couldNotDecode = AtomicBoolean(false)
        val lines = RepeatedLines()
        val session = FFmpegKit.executeWithArgumentsAsync(
            withoutLeftOvers(args).toTypedArray(),
            /* completeCallback */ { session ->
                val exit = session.returnCode?.value ?: -1
                lines.leftOut().forEach { Timber.tag("ENGINE").v("stderr %s", it) }
                Timber.tag("ENGINE").d("done token=%s exit=%d", token, exit)
                isOver.set(true)
                activeSessions.remove(token)
                // Waits for a place in the queue. If this one got lost, a failed run would pass for a good one
                trySendBlocking(EngineEvent.Completed(exit, couldNotDecode.get()))
                close()
            },
            /* logCallback */ { log ->
                val line = log.message?.trimEnd() ?: return@executeWithArgumentsAsync
                if (lines.isWorthNoting(line)) Timber.tag("ENGINE").v("stderr %s", line)
                if (line.startsWith("Error while decoding stream") || line.startsWith("Error while opening decoder")) {
                    couldNotDecode.set(true)
                }
                ProgressParser.parseLine(line)?.let { progress ->
                    trySend(progress)
                }
            },
            /* statisticsCallback */ null
        )

        activeSessions[token] = session.sessionId
        // A short run can be over before it is noted here. There is nothing left to cancel then
        if (isOver.get()) activeSessions.remove(token)
        Timber.tag("ENGINE").d("start sessionId=%d token=%s", session.sessionId, token)

        awaitClose {
            // Flow cancelled → send SIGINT to FFmpeg
            activeSessions.remove(token)?.let { sessionId ->
                Timber.tag("ENGINE").d("cancel sessionId=%d token=%s", sessionId, token)
                FFmpegKit.cancel(sessionId)
            }
        }
    }

    override suspend fun cancel(token: String) {
        if (token == "all") {
            // Cancel every active session. Used by JobService.cancelRunningJob().
            activeSessions.takeEach { t, sessionId ->
                Timber.tag("ENGINE").d("cancel(all) sessionId=%d token=%s", sessionId, t)
                FFmpegKit.cancel(sessionId)
            }
        } else {
            activeSessions.remove(token)?.let { sessionId ->
                Timber.tag("ENGINE").d("cancel(explicit) sessionId=%d token=%s", sessionId, token)
                FFmpegKit.cancel(sessionId)
            }
        }
    }

    companion object {
        /**
         * FFmpegKit runs FFmpeg inside the app and never sets `-copyts` back, so it stays on for
         * whatever runs next on the same thread. A split then gets parts with nothing in them.
         * Every command therefore starts by switching it off; a later `-copyts` still counts.
         */
        internal fun withoutLeftOvers(args: List<String>): List<String> = listOf("-nocopyts") + args
    }
}
