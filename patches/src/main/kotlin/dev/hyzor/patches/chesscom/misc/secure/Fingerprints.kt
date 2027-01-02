/*
 * Copyright 2026 Showshin
 * https://github.com/Showshin/Showshin-Patches
 *
 * Ported into hyzor's chess.com patches (GPL-3.0).
 */

@file:Suppress("ktlint:standard:filename")

package dev.hyzor.patches.chesscom.misc.secure

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall

/**
 * The calls that can set FLAG_SECURE. The methodCall filters use the patcher's reference index
 * instead of decoding every method; the patch then rewrites every matching call site.
 */
internal object WindowSetFlagsFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            definingClass = "Landroid/view/Window;",
            name = "setFlags",
            parameters = listOf("I", "I"),
            returnType = "V",
        ),
    ),
)

internal object WindowAddFlagsFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            definingClass = "Landroid/view/Window;",
            name = "addFlags",
            parameters = listOf("I"),
            returnType = "V",
        ),
    ),
)

internal object SurfaceViewSetSecureFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            definingClass = "Landroid/view/SurfaceView;",
            name = "setSecure",
            parameters = listOf("Z"),
            returnType = "V",
        ),
    ),
)
