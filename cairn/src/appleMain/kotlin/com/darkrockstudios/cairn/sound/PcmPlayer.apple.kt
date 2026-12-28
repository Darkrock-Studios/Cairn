package com.darkrockstudios.cairn.sound

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.set
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPCMFormatFloat32
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioPlayerNodeBufferLoops

/**
 * AVAudioEngine playback. A small rotation of player nodes lets one-shots
 * overlap. [prepareSession] runs before each engine start.
 *
 * An engine stops itself when the output device changes, and playing a node on
 * a stopped engine raises an NSException that Kotlin can't catch. So every play
 * goes through [runningOutput], which replaces a stopped engine; a new one also
 * picks up the new device's format.
 */
@OptIn(ExperimentalForeignApi::class)
internal class ApplePcmPlayer(private val prepareSession: () -> Unit = {}) : PcmPlayer {

    private class Output(val engine: AVAudioEngine) {
        val shotNodes = List(3) { AVAudioPlayerNode() }
        var shotIndex = 0
        val loopNode = AVAudioPlayerNode()
        val nodes get() = shotNodes + loopNode

        fun playLoop(buffer: AVAudioPCMBuffer) {
            loopNode.stop()
            loopNode.volume = 0f
            loopNode.play()
            loopNode.scheduleBuffer(buffer, null, AVAudioPlayerNodeBufferLoops, null)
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

    /** Null when there is nothing to play through. */
    private fun runningOutput(): Output? {
        output?.let { if (it.engine.running) return it }
        output = null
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
        loopBuffer?.let(fresh::playLoop)
        output = fresh
        return fresh
    }

    override fun playOneShot(samples: FloatArray, sampleRate: Int) {
        val output = runningOutput() ?: return
        val buffer = toBuffer(samples) ?: return
        val node = output.shotNodes[output.shotIndex]
        output.shotIndex = (output.shotIndex + 1) % output.shotNodes.size
        if (!node.playing) node.play()
        node.scheduleBuffer(buffer, null)
    }

    override fun startLoop(samples: FloatArray, sampleRate: Int) {
        val buffer = toBuffer(samples) ?: return
        loopBuffer = buffer
        runningOutput()?.playLoop(buffer)
    }

    override fun setLoopGain(gain: Float) {
        output?.loopNode?.volume = gain.coerceIn(0f, 1f)
    }

    override fun stopLoop() {
        loopBuffer = null
        output?.loopNode?.stop()
    }

    override fun unlock() = Unit

    override fun dispose() {
        loopBuffer = null
        output?.stop()
        output = null
    }

    private fun toBuffer(samples: FloatArray): AVAudioPCMBuffer? {
        val buffer = AVAudioPCMBuffer(format, samples.size.toUInt())
        val channel = buffer.floatChannelData?.get(0) ?: return null
        samples.forEachIndexed { i, v -> channel[i] = v }
        buffer.frameLength = samples.size.toUInt()
        return buffer
    }
}
