package dev.hyzor.patches.shared.gms

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException

/**
 * Makes `androidx.credentials` always use its Play services provider, which
 * [routePlayServicesToMicroG] points at Morphe MicroG.
 *
 * On Android 14 and newer the library prefers the system's Credential Manager. That one asks the
 * real Play services, which refuse a re-signed app (`UNREGISTERED_ON_API_CONSOLE`).
 */
internal fun useCredentialProviderFromPlayServices() {
    val choice = CredentialProviderFactoryFingerprint
    val factory = choice.classDef
    val providerType = choice.method.returnType
    val playServicesProvider = factory.methods.singleOrNull {
        it.returnType == providerType && it.parameterTypes.isEmpty()
    } ?: throw PatchException(
        "GmsCore support: ${factory.type} no longer has exactly one no-argument method returning " +
            "$providerType. Re-resolve CredentialProviderFactory's Play services provider.",
    )

    choice.method.addInstructions(
        0,
        """
            invoke-virtual { p0 }, ${factory.type}->${playServicesProvider.name}()$providerType
            move-result-object p0
            return-object p0
        """.trimIndent(),
    )
}
