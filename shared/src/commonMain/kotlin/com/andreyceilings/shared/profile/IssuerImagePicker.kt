package com.andreyceilings.shared.profile

import androidx.compose.ui.graphics.ImageBitmap

data class IssuerCrop(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

data class OptimizedIssuerImage(val mimeType: String, val width: Int, val height: Int, val bytes: ByteArray)

data class IssuerImageInput(
    val preview: ImageBitmap,
    val optimize: suspend (crop: IssuerCrop, signature: Boolean) -> OptimizedIssuerImage,
)

fun interface IssuerImagePicker {
    /** Null is dismissal. Platform decode errors are supplied as failed results. */
    fun pick(onResult: (Result<IssuerImageInput>?) -> Unit)
}
