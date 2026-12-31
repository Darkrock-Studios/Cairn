package com.darkrockstudios.cairn.sound

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.set
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPCMFormatFloat32
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioPlayerNodeBufferInterrupts
import platform.AVFAudio.AVAudioPlayerNodeBufferLoops
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * AVAudioEngine playback. A small rotation of player nodes lets one-shots
 * overlap. [prepareSession] runs before each engine start.
 *
 * An engine stops itself when the output device changes, at any moment, and
 * `play()` on a stopped engine raises an NSException that Kotlin can't catch.
 * So `play()` is called only right after a start, and the nodes then stay
 * playing: scheduling a buffer is safe either way. [runningOutput] replaces a
 * stopped engine, which also picks up the new device's format.
 */
@OptIn(ExperimentalForeignApi::class)
internal class ApplePcmPlayer(private val prepareSession: () -> Unit = {}) : PcmPlayer {

    private class Output(val engine: AVAudioEngine) {
        val shotNodes = List(3) { AVAudioPlayerNode() }
        var shotIndex = 0
        val loopNode = AVAudioPlayerNode()
        val nodes get() = shotNodes + loopNode

        fun playLoop(buffer: AVAudioPCMBuffer) {
            loopNode.volume = 0f
            loopNode.scheduleBuffer(
                buffer,
                atTime = null,
                options = AVAudioPlayerNodeBufferLoops or AVAudioPlayerNodeBufferInterrupts,
                completionHandler = null,
            )
        }

        fun stop() {
            nodes.forEach { it.stop() }
            engine.stop()
        }
    }

    private val format = AVAudioFormat(
        commonFormat = AVAudioPCMFormatFloat32,
        sampleRate = 44100.0,
        channels = 1u,
        interleaved = false,
    )
    private var output: Output? = null
    private var loopBuffer: AVAudioPCMBuffer? = null
    private var lastStart: TimeSource.Monotonic.ValueTimeMark? = null

    /**
     * Null when there is nothing to play through. Starts are spaced out: the hum
     * asks on every frame.
     */
    private fun runningOutput(): Output? {
        output?.let { if (it.engine.running) return it }
        output = null
        lastStart?.let { if (it.elapsedNow() < RESTART_INTERVAL) return null }
        lastStart = TimeSource.Monotonic.markNow()
        prepareSession()

        val engine = AVAudioEngine()
        // Zero when there is no output device; touching the mixer then raises.
        if (engine.outputNode.outputFormatForBus(0u).sampleRate <= 0.0) return null
        val fresh = Output(engine)
        fresh.nodes.forEach { node ->
            engine.attachNode(node)
            engine.connect(node, engine.mainMixerNode, format)
        }
        if (!engine.startAndReturnError(null)) return null
        fresh.nodes.forEach { it.play() }
        loopBuffer?.let(fresh::playLoop)
        output = fresh
        return fresh
    }

    override fun playOneShot(samples: FloatArray, sampleRate: Int) {
        val output = runningOutput() ?: return
        val buffer = toBuffer(samples) ?: return
        val node = output.shotNodes[output.shotIndex]
        output.shotIndex = (output.shotIndex + 1) % output.shotNodes.size
        node.scheduleBuffer(buffer, null)
    }

    override fun startLoop(samples: FloatArray, sampleRate: Int) {
        val buffer = toBuffer(samples) ?: return
        loopBuffer = buffer
        runningOutput()?.playLoop(buffer)
    }

    override fun setLoopGain(gain: Float) {
        val output = if (gain > 0f && loopBuffer != null) runningOutput() else output
        output?.loopNode?.volume = gain.coerceIn(0f, 1f)
    }

    override fun stopLoop() {
        loopBuffer = null
        // Muted, not stopped: a stopped node would need play() again.
        output?.loopNode?.volume = 0f
    }

    override fun unlock() = Unit

    override fun dispose() {
        loopBuffer = null
        output?.stop()
        output = null
        lastStart = null
    }

    private fun toBuffer(samples: FloatArray): AVAudioPCMBuffer? {
        val buffer = AVAudioPCMBuffer(format, samples.size.toUInt())
        val channel = buffer.floatChannelData?.get(0) ?: return null
        samples.forEachIndexed { i, v -> channel[i] = v }
        buffer.frameLength = samples.size.toUInt()
        return buffer
    }

    private companion object {
        val RESTART_INTERVAL = 1.seconds
    }
}
