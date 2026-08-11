package com.example.blufi.qr

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

data class BlufiQrContact(
    val name: String,
    val userId: String,
    val endpointHost: String? = null,
    val endpointPort: Int = 0,
    val endpointHosts: List<String> = emptyList(),
    val publicKey: String? = null
)

fun buildBlufiQrPayload(
    name: String,
    userId: String,
    endpointHost: String? = null,
    endpointPort: Int = 0,
    endpointHosts: List<String> = emptyList(),
    publicKey: String? = null
): String {
    val builder = Uri.Builder()
        .scheme("blufi")
        .authority("contact")
        .appendQueryParameter("name", name)
        .appendQueryParameter("id", userId)
    val cleanHosts = (listOfNotNull(endpointHost) + endpointHosts)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
    if (cleanHosts.isNotEmpty() && endpointPort > 0) {
        builder.appendQueryParameter("host", cleanHosts.first())
        builder.appendQueryParameter("hosts", cleanHosts.joinToString(","))
        builder.appendQueryParameter("port", endpointPort.toString())
    }
    if (!publicKey.isNullOrBlank()) {
        builder.appendQueryParameter("pk", publicKey)
    }
    return builder.build().toString()
}

fun parseBlufiQrPayload(raw: String): BlufiQrContact? {
    return runCatching {
        val uri = Uri.parse(raw)
        if (uri.scheme != "blufi" || uri.authority != "contact") return null
        val name = uri.getQueryParameter("name").orEmpty()
        val id = uri.getQueryParameter("id").orEmpty()
        val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() }
        val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 0
        val hosts = uri.getQueryParameter("hosts")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val publicKey = uri.getQueryParameter("pk")?.takeIf { it.isNotBlank() }
        if (name.isBlank() || id.isBlank()) null else BlufiQrContact(
            name = name,
            userId = id,
            endpointHost = host,
            endpointPort = port,
            endpointHosts = (listOfNotNull(host) + hosts).distinct(),
            publicKey = publicKey
        )
    }.getOrNull()
}

fun generateQrBitmap(content: String, size: Int = 900): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
    }
    return bitmap
}
