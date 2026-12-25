/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches), GPLv3.
 */

package dev.hyzor.patches.shared.gms

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * `GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int)I` — checks that
 * Play services is installed and signed by Google; Morphe MicroG has its own signature. The
 * class and method names are Play services internals (GMS is minified in the app), so the
 * anchor is the method's signature plus its unique invalid-signature log string instead of
 * the obfuscated name.
 */
internal object GooglePlayServicesAvailableFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "I",
    parameters = listOf("Landroid/content/Context;", "I"),
    strings = listOf(
        " requires Google Play services, but their signature is invalid.",
    ),
)

/**
 * androidx.credentials' `CredentialProviderFactory.getBestAvailableProvider(factory, request)`:
 * picks Android's own credential manager on Android 14 and newer, and Play services otherwise.
 * The class is minified in the apps, so the anchor is the signature and the request type string.
 */
internal object CredentialProviderFactoryFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("androidx.credentials.TYPE_CLEAR_RESTORE_CREDENTIAL"),
    custom = { method, classDef ->
        method.parameterTypes.map { it.toString() } == listOf(classDef.type, "Ljava/lang/Object;")
    },
)
