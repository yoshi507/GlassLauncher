package com.yoshi507.glasslauncher

import org.junit.Assert.*
import org.junit.Test

class GoogleSearchTest {
    @Test fun submitGoesToGoogleAppThenGoogleDotCom() {
        val specs = GoogleSearch.searchSpecs("  hello world & cats ")
        assertEquals(2, specs.size)
        assertEquals("android.intent.action.WEB_SEARCH", specs[0].action)
        assertEquals("com.google.android.googlequicksearchbox", specs[0].packageName)
        assertEquals("hello world & cats", specs[0].extras["query"])
        assertEquals("android.intent.action.VIEW", specs[1].action)
        assertEquals("https://www.google.com/search?q=hello+world+%26+cats", specs[1].data)
    }

    @Test fun micTriesGoogleVoiceBeforeRecognizerFallback() {
        val specs = GoogleSearch.voiceSpecs()
        assertEquals(3, specs.size)
        // Google voice search, scoped to the Google app
        assertEquals("android.speech.action.WEB_SEARCH", specs[0].action)
        assertEquals("com.google.android.googlequicksearchbox", specs[0].packageName)
        assertEquals("android.intent.action.VOICE_SEARCH", specs[1].action)
        assertEquals("com.google.android.googlequicksearchbox", specs[1].packageName)
        // Generic recogniser fallback, web-search language model
        assertEquals("android.speech.action.RECOGNIZE_SPEECH", specs[2].action)
        assertNull(specs[2].packageName)
        assertEquals("web_search", specs[2].extras["android.speech.extra.LANGUAGE_MODEL"])
    }

    @Test fun cameraTargetsGoogleLensOnly() {
        val specs = GoogleSearch.lensSpecs()
        assertTrue(specs.isNotEmpty())
        assertEquals("com.google.ar.lens", specs[0].packageName)
        assertEquals("com.google.android.apps.lens.MainActivity", specs[0].componentClass)
        assertTrue(specs.any {
            it.packageName == "com.google.android.googlequicksearchbox" &&
                it.componentClass == "com.google.android.apps.search.lens.LensActivity"
        })
        // No generic camera fallback pretending to be Lens
        assertTrue(specs.none { it.action == "android.media.action.IMAGE_CAPTURE" })
    }

    @Test fun googleAppTapOpensGoogleSearch() {
        val specs = GoogleSearch.googleAppSpecs()
        assertEquals("com.google.android.googlequicksearchbox", specs[0].packageName)
        assertEquals("https://www.google.com/", specs[1].data)
    }
}
