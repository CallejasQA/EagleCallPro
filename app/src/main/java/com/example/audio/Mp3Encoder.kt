package com.example.audio

import com.github.axet.lamejni.Lame

interface Mp3Encoder {
    fun open(sampleRate: Int, channels: Int, bitrateKbps: Int, quality: Int)
    fun encode(pcm: ShortArray, offset: Int, samplesCount: Int): ByteArray
    fun closeAndFlush(): ByteArray
}

class LameMp3Encoder : Mp3Encoder {
    private var lame: Lame? = null

    override fun open(sampleRate: Int, channels: Int, bitrateKbps: Int, quality: Int) {
        closeAndFlush()
        val instance = Lame()
        instance.open(channels, sampleRate, bitrateKbps, quality)
        lame = instance
    }

    override fun encode(pcm: ShortArray, offset: Int, samplesCount: Int): ByteArray {
        val instance = lame ?: return ByteArray(0)
        return instance.encode(pcm, offset, samplesCount) ?: ByteArray(0)
    }

    override fun closeAndFlush(): ByteArray {
        val instance = lame ?: return ByteArray(0)
        lame = null
        return runCatching { instance.close() ?: ByteArray(0) }
            .getOrDefault(ByteArray(0))
    }
}
