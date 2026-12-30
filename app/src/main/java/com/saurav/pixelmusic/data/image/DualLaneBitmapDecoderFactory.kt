package com.saurav.pixelmusic.data.image

import android.graphics.Bitmap
import android.os.Build
import coil3.ImageLoader
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.request.bitmapConfig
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
    private val delegate = BitmapFactoryDecoder.Factory(
        parallelismLock = Semaphore(permits = hwPermits + swPermits)
    )

    override fun create(
        result: SourceFetchResult,
        options: Options,
        imageLoader: ImageLoader
    ): Decoder {
        val inner = delegate.create(result, options, imageLoader)
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            options.bitmapConfig == Bitmap.Config.HARDWARE
        val gate = if (isHardware) hardwareDecodeGate else softwareDecodeGate
        return Decoder {
            gate.withPermit {
                inner.decode()
            }
        }
    }
}
