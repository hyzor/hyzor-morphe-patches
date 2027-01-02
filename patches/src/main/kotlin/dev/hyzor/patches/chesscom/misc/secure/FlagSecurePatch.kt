/*
 * Copyright 2026 Showshin
 * https://github.com/Showshin/Showshin-Patches
 *
 * Ported into hyzor's chess.com patches (GPL-3.0).
 */

package dev.hyzor.patches.chesscom.misc.secure

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import dev.hyzor.patches.chesscom.misc.settings.settingsPatch
import dev.hyzor.patches.chesscom.shared.Constants
import dev.hyzor.patches.chesscom.shared.markFeaturePatched

private const val FLAG_SECURE = "${Constants.EXTENSION_PACKAGE}/misc/FlagSecure;"

private data class HookTarget(
    val definingClass: String,
    val name: String,
    val params: List<String>,
    val replacement: String,
)

private val HOOKS = listOf(
    HookTarget(
        definingClass = "Landroid/view/Window;",
        name = "setFlags",
        params = listOf("I", "I"),
        replacement = "$FLAG_SECURE->setFlags(Landroid/view/Window;II)V",
    ),
    HookTarget(
        definingClass = "Landroid/view/Window;",
        name = "addFlags",
        params = listOf("I"),
        replacement = "$FLAG_SECURE->addFlags(Landroid/view/Window;I)V",
    ),
    HookTarget(
        definingClass = "Landroid/view/SurfaceView;",
        name = "setSecure",
        params = listOf("Z"),
        replacement = "$FLAG_SECURE->setSecure(Landroid/view/SurfaceView;Z)V",
    ),
)

private fun Instruction.matchingHook(): HookTarget? {
    if (opcode != Opcode.INVOKE_VIRTUAL && opcode != Opcode.INVOKE_VIRTUAL_RANGE) return null
    val reference = (this as? ReferenceInstruction)?.reference as? MethodReference ?: return null
    return HOOKS.firstOrNull { hook ->
        reference.definingClass == hook.definingClass &&
            reference.name == hook.name &&
            reference.returnType == "V" &&
            reference.parameterTypes.map(CharSequence::toString) == hook.params
    }
}

private fun Instruction.toStaticCall(target: String): String = when (this) {
    is RegisterRangeInstruction -> {
        val start = startRegister
        val end = start + registerCount - 1
        "invoke-static/range { v$start .. v$end }, $target"
    }
    is FiveRegisterInstruction -> {
        val regs = listOf(registerC, registerD, registerE, registerF, registerG)
            .take(registerCount)
            .joinToString(", ") { "v$it" }
        "invoke-static { $regs }, $target"
    }
    else -> error("Unsupported invoke instruction: $opcode")
}

@Suppress("unused")
val flagSecurePatch = patch(
    name = "Disable FLAG_SECURE",
    description = "Allows screenshots, screen recording and screen sharing, including while a live " +
        "game is open. Switch it on or off in hyzor's Patches.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch)

    execute {
        markFeaturePatched("flagSecurePatched")

        val types = listOf(
            WindowSetFlagsFingerprint,
            WindowAddFlagsFingerprint,
            SurfaceViewSetSecureFingerprint,
        ).flatMap { fingerprint ->
            fingerprint.matchAllOrNull().orEmpty().map { it.originalClassDef.type }
        }
            .filterNot { it.startsWith(Constants.EXTENSION_PACKAGE) }
            .toSet()

        for (type in types) {
            mutableClassDefBy(type).methods.forEach { method ->
                // Snapshot: replaceInstruction mutates the live list.
                val instructions = method.implementation?.instructions?.toList() ?: return@forEach
                instructions.forEachIndexed { index, instruction ->
                    val hook = instruction.matchingHook() ?: return@forEachIndexed
                    method.replaceInstruction(index, instruction.toStaticCall(hook.replacement))
                }
            }
        }
    }
}
