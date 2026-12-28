package com.example.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Wraps ExoPlayer's upstream DataSource to transparently tee live media bytes
 * into the active recorder without opening a second HTTP connection (zero HTTP 403).
 */
@OptIn(UnstableApi::class)
class RecordingDataSourceFactory(
    private val upstreamFactory: DataSource.Factory,
    private val onStreamBytes: (ByteArray, Int, Int) -> Unit
) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        return RecordingDataSource(
            upstream = upstreamFactory.createDataSource(),
            onStreamBytes = onStreamBytes
        )
    }
}

@OptIn(UnstableApi::class)
private class RecordingDataSource(
    private val upstream: DataSource,
    private val onStreamBytes: (ByteArray, Int, Int) -> Unit
) : DataSource {

    private var shouldTee = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        shouldTee = isBinaryMediaUri(dataSpec.uri)
        return upstream.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val bytesRead = upstream.read(buffer, offset, length)
        if (bytesRead > 0 && shouldTee) {
            onStreamBytes(buffer, offset, bytesRead)
        }
        return bytesRead
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        shouldTee = false
        upstream.close()
    }

    private fun isBinaryMediaUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val full = uri.toString().lowercase()
        val path = full.substringBefore('?').substringBefore('#')
        if (path.endsWith(".m3u8") ||
            path.endsWith(".m3u") ||
            path.endsWith(".mpd") ||
            path.endsWith(".ism") ||
            path.endsWith(".ism/manifest") ||
            path.endsWith(".vtt") ||
            path.endsWith(".srt") ||
            path.endsWith(".ass") ||
            path.endsWith(".xml") ||
            path.endsWith(".json") ||
            path.endsWith(".txt") ||
            path.endsWith(".key")
        ) {
            return false
        }
        if (full.contains("output=m3u8") || full.contains("output=hls")) {
            return false
        }
        return true
    }
}
