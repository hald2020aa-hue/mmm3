package com.nn7.grabit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaOptionsTest {
    private fun ids(options: JSONArray): List<String> =
        (0 until options.length()).map { options.getJSONObject(it).getString("id") }

    @Test fun directVideoWithUnknownSizeShowsVideoOnly() {
        val info = JSONObject().put("url", "https://example.org/v.mp4").put("ext", "mp4")
        assertEquals(listOf("v:best"), ids(Engine.buildOptions(info)))
    }

    @Test fun audioOnlyDoesNotOfferFakeVideo() {
        val track = JSONObject().put("ext", "m4a").put("acodec", "aac").put("vcodec", "none")
        val info = JSONObject().put("formats", JSONArray().put(track))
        assertTrue(ids(Engine.buildOptions(info)).let { it.isNotEmpty() && it.all { id -> id.startsWith("a:") } })
    }

    @Test fun noFormatsForUnsupportedFile() {
        assertTrue(ids(Engine.buildOptions(JSONObject().put("url", "https://example.org/doc.pdf").put("ext", "pdf"))).isEmpty())
    }
}
