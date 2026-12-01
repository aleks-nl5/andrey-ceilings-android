package com.andreyceilings.shared.estimate

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/** Exact vector paths from docs/branding/libellaro/svg/logo_horizontal_mono.svg.
 * The localized slogan is a separate text mark; no platform font or image dependency.
 */
internal class LibellaroPdfBrand : DocumentMark {
    private data class Mark(val path: Path, val stroke: Float = 0f, val offset: Float = 0f)
    private fun path(data: String) = PathParser().parsePathString(data).toPath()
    private val icon = listOf(
        Mark(path("M31 36 L36 31 H46 M62 31 H72 L77 36"), stroke = 2.4f),
        Mark(path("M29 57 L54 38 L79 57"), stroke = 3.7f),
        Mark(path("M54 29 A4.5 4.5 0 1 1 53.999 38 A4.5 4.5 0 1 1 54 29 Z"), stroke = 2.6f),
        Mark(path("M27 59 H81"), stroke = 5.4f),
        Mark(path("M54 62 V70"), stroke = 2.8f),
        Mark(path("M54 70 L59 75 L54 83 L49 75 Z"))
    )
    private val wordmark = listOf(
        Mark(path("M570 239C567 172 545 120 506 83C493 70 473 59 446 49C420 39 398 34 380 34L227 31V658H321V689H44V658H138V31H44V0H589L602 239Z"), offset = 0f),
        Mark(path("M197 612C197 645 173 666 142 666C115 666 89 639 89 612C89 584 115 559 142 559C171 559 198 584 197 612ZM189 456H27V429H85C97 429 105 421 107 406V50C107 35 97 27 85 27H27V0H269V27H211C199 27 189 35 189 50Z"), offset = 633f),
        Mark(path("M150 703H-15V675H32C54 675 66 664 67 640V-9H80L116 27C149 3 190 -9 238 -9C311 -9 374 20 426 79C479 138 506 203 506 278C506 336 490 383 458 420C426 461 381 481 325 481C278 481 236 466 199 435C177 419 161 402 150 383ZM419 246C419 122 355 47 273 42C240 41 211 47 185 60C162 72 150 84 150 96V320C150 338 163 358 187 380C216 404 248 416 282 416C327 416 362 398 387 363C409 331 419 293 419 246Z"), offset = 905f),
        Mark(path("M431 232C432 245 433 257 433 269C433 325 416 370 383 406C348 445 303 464 247 464C179 464 124 438 83 388C43 340 24 283 24 214C24 148 43 94 80 54C120 12 175 -9 246 -9C316 -9 374 20 421 78L408 88C359 57 319 42 289 42C231 42 187 60 157 95C128 127 113 174 113 232ZM345 268C312 266 235 267 114 270C114 321 127 362 151 391C174 418 204 432 243 432C275 432 301 416 320 383C337 354 345 315 345 268Z"), offset = 1441f),
        Mark(path("M272 27H214C201 27 191 35 191 50V688H27V661H74C95 661 107 650 108 627L109 50C109 35 99 27 86 27H28V0H272Z"), offset = 1894f),
        Mark(path("M272 27H214C201 27 191 35 191 50V688H27V661H74C95 661 107 650 108 627L109 50C109 35 99 27 86 27H28V0H272Z"), offset = 2167f),
        Mark(path("M480 28H422C410 28 399 36 399 50V268C399 337 386 388 360 420C334 449 294 464 242 464C211 464 182 459 153 448C109 430 85 401 84 361C83 326 99 309 133 309C148 306 178 320 176 341C173 349 153 362 153 379C154 417 184 436 239 436C272 436 295 420 308 389C317 367 321 332 320 285L222 268C165 258 122 243 93 225C52 199 32 159 32 107C32 70 43 40 67 19C89 -2 117 -12 152 -12C205 -12 261 20 320 82V0H480ZM320 122C289 79 236 44 194 45C153 48 117 78 117 125C117 164 141 206 177 219C218 235 265 245 320 252Z"), offset = 2440f),
        Mark(path("M107 50C104 35 96 27 84 27H28V0H271V27H213C200 27 192 35 190 50V276C190 304 199 329 217 350C235 373 256 384 277 384C308 384 330 369 343 340C376 343 393 363 393 400C393 436 368 468 327 468C293 468 262 453 232 423C213 403 199 384 191 365V457H27V429H73C95 429 106 418 107 395V50Z"), offset = 2928f),
        Mark(path("M506 244C506 307 485 360 442 402C400 445 347 467 284 467C129 467 35 368 35 218C35 151 55 96 95 53C136 11 188 -11 249 -10C325 -9 387 15 434 62C482 109 506 170 506 244ZM415 202C415 152 405 111 386 78C363 40 331 22 289 22C232 22 189 48 160 102C137 145 126 197 126 259C126 376 172 434 263 434C307 434 343 411 372 366C400 321 415 267 415 202Z"), offset = 3323f)
    )

    override fun draw(scope: DrawScope) = with(scope) {
        val ink = Color(0xFF202020)
        translate(252f, 800f) {
            scale(0.115f, 0.115f, pivot = Offset.Zero) {
                translate(13f, 12f) {
                    scale(2f, 2f, pivot = Offset.Zero) {
                        icon.forEach {
                            if (it.stroke > 0) drawPath(it.path, ink,
                                style = Stroke(it.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            else drawPath(it.path, ink)
                        }
                    }
                }
                translate(225.8388f, 170.4386f) {
                    scale(0.1400264f, -0.1400264f, pivot = Offset.Zero) {
                        wordmark.forEach { mark ->
                            translate(mark.offset, 0f) { drawPath(mark.path, ink) }
                        }
                    }
                }
            }
        }
    }
}
