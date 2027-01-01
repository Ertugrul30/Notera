package com.inknote.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Harici ses dosyası gerektirmeden gerçekçi kağıt sayfası çevirme hışırtısı (~220 ms)
 * sentezleyen ve düşük gecikmeyle oynatan hafif ses oynatıcı.
 */
object PageTurnSoundPlayer {

    private const val SAMPLE_RATE = 22050
    private const val DURATION_MS = 230
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val cachedPcm: ShortArray by lazy { synthesizePageTurnPcm() }

    fun play() {
        scope.launch {
            runCatching {
                val pcm = cachedPcm
                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((DURATION_MS + 60).toLong())
                track.stop()
                track.release()
            }
        }
    }

    /**
     * Doğal kitap sayfası çevirme sesi:
     * - 2 kutuplu bant geçiren filtre ile yumuşak kağıt sürtünme dokusu (swish)
     * - Başlangıçta hafif kalkış, ortada kağıt hışırtısı zirvesi, sonda yumuşak yerleşme.
     */
    private fun synthesizePageTurnPcm(): ShortArray {
        val sampleCount = (SAMPLE_RATE * DURATION_MS) / 1000
        val out = ShortArray(sampleCount)
        val rng = Random(4207)

        var lp1 = 0.0
        var lp2 = 0.0
        var hpPrevIn = 0.0
        var hpPrevOut = 0.0

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount.toDouble()
            val white = rng.nextDouble(-1.0, 1.0)

            // Sayfa çevrilirken frekansın hafif yükselip düşmesi (gerçek kağıt swish karakteri)
            val cutoff = 0.16 + 0.22 * sin(t * PI)
            lp1 += cutoff * (white - lp1)
            lp2 += cutoff * (lp1 - lp2)

            // Yüksek geçiren filtre (alt uğultuyu temizle)
            val hp = 0.86 * (hpPrevOut + lp2 - hpPrevIn)
            hpPrevIn = lp2
            hpPrevOut = hp

            // Zarif zarf: hızlı kalkış, yumuşak hışırtı tepe noktası + sonda hafif kapanış dokunuşu
            val swishEnv = sin(t * PI) * sin(t * PI) * (0.65 + 0.35 * sin(t * PI * 2.2))
            val settleEnv = if (t > 0.72) {
                val u = (t - 0.72) / 0.28
                0.22 * exp(-u * 6.0) * sin(u * PI * 3.0)
            } else 0.0

            val sample = (hp * swishEnv * 1.9 + lp1 * settleEnv * 0.45).coerceIn(-0.95, 0.95)
            out[i] = (sample * Short.MAX_VALUE * 0.58).toInt().toShort()
        }
        return out
    }
}
