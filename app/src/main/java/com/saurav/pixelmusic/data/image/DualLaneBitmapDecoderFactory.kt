package com.saurav.pixelmusic.data.image

import android.graphics.Bitmap
import android.os.Build
import coil.ImageLoader
import coil.decode.BitmapFactoryDecoder
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.SourceResult
import coil.request.Options
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Separates Hardware (`Bitmap.Config.HARDWARE`) and Software (`ARGB_8888`) bitmap decoding
 * into independent concurrency lanes strictly at the decode stage—without ever throttling
 * OkHttp's HTTP/2 network fetching in the interceptor chain.
 */
class DualLaneBitmapDecoderFactory(
    private val hwPermits: Int = ArtworkSingleFlightInterceptor.HW_LANE_PERMITS,
    private val swPermits: Int = ArtworkSingleFlightInterceptor.SW_LANE_PERMITS
) : Decoder.Factory {

    private val hardwareDecodeGate = Semaphore(permits = hwPermits)
    private val softwareDecodeGate = Semaphore(permits = swPermits)
    private val delegate = BitmapFactoryDecoder.Factory(maxParallelism = hwPermits + swPermits)

    override fun create(
        result: SourceResult,
        options: Options,
        imageLoader: ImageLoader
    ): Decoder {
        val inner = delegate.create(result, options, imageLoader)
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            options.config == Bitmap.Config.HARDWARE
        val gate = if (isHardware) hardwareDecodeGate else softwareDecodeGate
        return Decoder {
            gate.withPermit {
                inner.decode()
            }
        }
    }
}
