package com.yoshi507.glasslauncher

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import java.net.URLEncoder

/**
 * Real intents behind the Pixel/Google search bar.
 *
 * Every action is described first as a plain [IntentSpec] so the exact
 * action/package/component/extras can be unit-tested without Android stubs,
 * then converted to a real [Intent] at launch time. Nothing here fakes a
 * result: if Google / Lens / a speech recogniser is not on the phone, the
 * caller is told so and the user sees an honest message.
 */
data class IntentSpec(
    val action: String,
    val packageName: String? = null,
    val componentClass: String? = null,
    val data: String? = null,
    val extras: Map<String, String> = emptyMap(),
) {
    fun toIntent(): Intent {
        val intent = Intent(action)
        if (packageName != null && componentClass != null)
            intent.component = ComponentName(packageName, componentClass)
        else if (packageName != null) intent.setPackage(packageName)
        if (data != null) intent.data = Uri.parse(data)
        extras.forEach { (k, v) -> intent.putExtra(k, v) }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent
    }
}

object GoogleSearch {
    const val GOOGLE_PACKAGE = "com.google.android.googlequicksearchbox"
    const val LENS_PACKAGE = "com.google.ar.lens"

    fun googleSearchUrl(query: String): String =
        "https://www.google.com/search?q=" + URLEncoder.encode(query.trim(), "UTF-8")

    /** Submit a typed query to Google: Google app first, google.com as fallback. */
    fun searchSpecs(query: String): List<IntentSpec> {
        val q = query.trim()
        return listOf(
            IntentSpec(Intent.ACTION_WEB_SEARCH, packageName = GOOGLE_PACKAGE,
                extras = mapOf(SearchManager.QUERY to q)),
            IntentSpec(Intent.ACTION_VIEW, data = googleSearchUrl(q)),
        )
    }

    /** Tapping the G with no query: open the Google app's search UI. */
    fun googleAppSpecs(): List<IntentSpec> = listOf(
        IntentSpec(Intent.ACTION_WEB_SEARCH, packageName = GOOGLE_PACKAGE,
            extras = mapOf(SearchManager.QUERY to "")),
        IntentSpec(Intent.ACTION_VIEW, data = "https://www.google.com/"),
    )

    /**
     * Mic: Google voice search first (Google app), then the generic
     * [RecognizerIntent] speech recogniser, whose result the caller submits
     * to Google search. The recogniser spec is last and is launched for a
     * result by the UI, not fire-and-forget.
     */
    fun voiceSpecs(): List<IntentSpec> = listOf(
        IntentSpec(RecognizerIntent.ACTION_WEB_SEARCH, packageName = GOOGLE_PACKAGE),
        IntentSpec("android.intent.action.VOICE_SEARCH", packageName = GOOGLE_PACKAGE),
        recognizerSpec(),
    )

    fun recognizerSpec(): IntentSpec = IntentSpec(
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
        extras = mapOf(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL to RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH,
            RecognizerIntent.EXTRA_PROMPT to "Speak to search Google",
        ),
    )

    /**
     * Camera: Google Lens. Standalone Lens app first, then the Lens activity
     * inside the Google app. No fake camera screen if neither exists.
     */
    fun lensSpecs(): List<IntentSpec> = listOf(
        IntentSpec(Intent.ACTION_MAIN, packageName = LENS_PACKAGE,
            componentClass = "com.google.android.apps.lens.MainActivity"),
        IntentSpec(Intent.ACTION_MAIN, packageName = GOOGLE_PACKAGE,
            componentClass = "com.google.android.apps.search.lens.LensActivity"),
        IntentSpec(Intent.ACTION_VIEW, packageName = LENS_PACKAGE, data = "googlelens://"),
    )

    /** First spec that actually resolves on this phone, or null. */
    fun firstResolvable(ctx: Context, specs: List<IntentSpec>): Intent? {
        for (spec in specs) {
            val intent = spec.toIntent()
            val resolved = try {
                ctx.packageManager.resolveActivity(intent, 0)
            } catch (e: Exception) { null }
            if (resolved != null) return intent
        }
        return null
    }

    /** Launch the first resolvable spec. Returns false if none resolve. */
    fun launchFirst(ctx: Context, specs: List<IntentSpec>): Boolean {
        val intent = firstResolvable(ctx, specs) ?: return false
        return try { ctx.startActivity(intent); true } catch (e: Exception) { false }
    }

    fun submit(ctx: Context, query: String): Boolean {
        if (query.isBlank()) return launchFirst(ctx, googleAppSpecs())
        if (launchFirst(ctx, searchSpecs(query))) return true
        Toast.makeText(ctx, "No browser or Google app found to search with", Toast.LENGTH_LONG).show()
        return false
    }

    fun openLens(ctx: Context): Boolean {
        if (launchFirst(ctx, lensSpecs())) return true
        Toast.makeText(ctx,
            "Google Lens isn't available on this phone (no Lens or Google app found)",
            Toast.LENGTH_LONG).show()
        return false
    }
}
