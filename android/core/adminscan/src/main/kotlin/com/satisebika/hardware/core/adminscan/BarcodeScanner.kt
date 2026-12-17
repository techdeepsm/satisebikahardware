package com.satisebika.hardware.core.adminscan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Opens Google's camera scanner and hands back the code it read. Pressing back gives nothing.
 * [onUnavailable] runs when the phone can't scan (no Google Play services, or no camera).
 */
@Composable
fun rememberBarcodeScan(onCode: (String) -> Unit, onUnavailable: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val latestOnCode by rememberUpdatedState(onCode)
    val latestOnUnavailable by rememberUpdatedState(onUnavailable)
    return remember(context) {
        {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_CODE_128,
                    Barcode.FORMAT_CODE_39,
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_QR_CODE,
                )
                .build()
            runCatching {
                GmsBarcodeScanning.getClient(context, options).startScan()
                    .addOnSuccessListener { barcode ->
                        val code = BarcodeText.clean(barcode.rawValue)
                        if (code != null) latestOnCode(code)
                    }
                    .addOnFailureListener { latestOnUnavailable() }
            }.onFailure { latestOnUnavailable() }
            Unit
        }
    }
}

object BarcodeText {
    /** The scanned text without spaces around it, or null when there is nothing to use. */
    fun clean(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= 64 }
}
