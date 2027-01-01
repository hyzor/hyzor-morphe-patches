/*
 * Original patch for this bundle, 2026.
 */

package dev.hyzor.patches.yahoofinance.misc

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import dev.hyzor.patches.shared.signature.spoofCertificateHeaderPatch
import dev.hyzor.patches.yahoofinance.shared.Constants.YAHOO_FINANCE
import dev.hyzor.patches.yahoofinance.shared.methodByShape
import dev.hyzor.patches.yahoofinance.shared.parameterRegisterCount

private const val FINANCE = "Lcom/yahoo/mobile/client/android/finance/"
private const val ONBOARDING_V2 = "${FINANCE}home/onboarding/v2/"
private const val INCEPTION_ONBOARDING = "${FINANCE}inception/onboarding/"
private const val SEARCH_USECASE = "${FINANCE}search/usecase/"
private const val PORTFOLIO_DOMAIN = "${FINANCE}portfolio/v2/domain/"
private const val CONTINUATION = "Lkotlin/coroutines/jvm/internal/c;"
private const val UNIT = "sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;\nreturn-object v0"
private const val EMPTY_LIST = "sget-object v0, Lkotlin/collections/j0;->a:Lkotlin/collections/j0;\nreturn-object v0"

private fun Method.references(test: (Any) -> Boolean) = implementation?.instructions?.any {
    it is ReferenceInstruction && test(it.reference)
} == true

/** The v2 onboarding coroutine that seeds a first watchlist from OnboardingV2ViewModel.g1. */
private fun Method.seedsV2Watchlist(): Boolean {
    val creates = references {
        it is MethodReference && it.definingClass.startsWith(PORTFOLIO_DOMAIN) && it.name == "a"
    }
    val readsSeed = references {
        it is FieldReference && it.name == "g1" && it.definingClass.endsWith("/OnboardingV2ViewModel;")
    }
    return creates && readsSeed
}

/** The legacy onboarding coroutine that seeds a first watchlist with PREF_HOME_DEFAULT_WATCHLIST_CREATED. */
private fun Method.seedsInceptionWatchlist() = references {
    (it is StringReference && it.string == "PREF_HOME_DEFAULT_WATCHLIST_CREATED") ||
        (it is MethodReference && it.definingClass.startsWith(PORTFOLIO_DOMAIN) && it.name == "a")
}

/** The search flow that returns the default symbols for Home's first watchlist. */
private fun Method.readsDefaultSymbolCount() = references {
    it is FieldReference && it.name == "\$numSymbol" && it.type == "I"
}

private fun requireLocal(method: MutableMethod, role: String) {
    val implementation = method.implementation ?: throw PatchException("$role has no code")
    if (implementation.registerCount <= method.parameterRegisterCount()) {
        throw PatchException("$role has no local register for the early return")
    }
}

// Yahoo Finance 26.25.1 — Disable default watchlist.
//
// On a fresh install the app creates a default watchlist ("My List" while signed
// out, "My Watchlist" after sign-in) and seeds it with TSLA, AAPL, GOOG, NVDA,
// AMZN, MSFT and META. It happens in three places:
//
//   - home/onboarding/v2/m0: the v2 onboarding coroutine creates it from the
//     static seed list OnboardingV2ViewModel.g1.
//   - inception/onboarding/j: the legacy onboarding coroutine creates it on
//     completion, or adds the seed symbols to an existing empty watchlist.
//   - home/p8: Home's refresh retries the creation while the
//     PREF_HOME_DEFAULT_WATCHLIST_CREATED preference is false, getting the seed
//     symbols from search.usecase.d (numSymbol = 7; the advanced chart calls the
//     same flow with 5 and is left alone).
//
// The two onboarding coroutines return Unit at entry, and the search flow returns
// an empty list only when it asks for 7 symbols, so Home's "list is empty" guard
// skips the creation. Creating a watchlist from a quote page or the add-symbol
// screen is untouched.

@Suppress("unused")
val disableDefaultWatchlistPatch = patch(
    name = "Disable default watchlist",
    description = "Stops the app from creating and seeding its default watchlist on new or empty accounts.",
) {
    compatibleWith(YAHOO_FINANCE)
    dependsOn(spoofCertificateHeaderPatch)

    execute {
        val v2 = methodByShape(
            ONBOARDING_V2,
            "invokeSuspend",
            listOf("Ljava/lang/Object;"),
            "Ljava/lang/Object;",
        ) { it.seedsV2Watchlist() }
        requireLocal(v2, "v2 onboarding watchlist seed")
        v2.addInstructions(0, UNIT)

        val legacy = methodByShape(
            INCEPTION_ONBOARDING,
            null,
            listOf("Ljava/util/List;", CONTINUATION),
            "Ljava/lang/Object;",
        ) { it.seedsInceptionWatchlist() }
        requireLocal(legacy, "legacy onboarding watchlist seed")
        legacy.addInstructions(0, UNIT)

        val symbols = methodByShape(
            SEARCH_USECASE,
            "invokeSuspend",
            listOf("Ljava/lang/Object;"),
            "Ljava/lang/Object;",
        ) { it.readsDefaultSymbolCount() }
        val symbolsImplementation = symbols.implementation
            ?: throw PatchException("${symbols.definingClass}->${symbols.name} has no code")
        if (symbolsImplementation.registerCount < 2) {
            throw PatchException("${symbols.definingClass}->${symbols.name} has no local registers for the seed guard")
        }
        symbols.addInstructions(
            0,
            """
                iget v0, p0, ${symbols.definingClass}->${'$'}numSymbol:I
                const/4 v1, 0x7
                if-ne v0, v1, :msp_orig
                $EMPTY_LIST
            """,
            ExternalLabel("msp_orig", symbols.getInstruction(0)),
        )
    }
}
