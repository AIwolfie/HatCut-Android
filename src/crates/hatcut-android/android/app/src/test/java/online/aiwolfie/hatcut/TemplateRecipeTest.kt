package online.aiwolfie.hatcut

import online.aiwolfie.hatcut.engine.TemplateCodec
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TemplateRecipeTest {
    private val codec = TemplateCodec(emptyList(), listOf("Inter"))
    private val document = JSONObject("""{
        "name":"secret project","media":[{"path":"/private/path.jpg"}],
        "activeTimelineId":"t","timelines":[{"id":"t","video":{"width":1080,"height":1920,"rateNum":30},
        "tracks":[{"id":"track"},{"id":"overlay"}],"clips":[
        {"kind":"video","trackId":"track","start":0,"duration":3.5,"mediaId":"private",
         "keys":[{"property":"scale","at":0.5,"value":1.25}],"videoEffects":[{"id":"user.private"}]},
        {"kind":"text","trackId":"overlay","start":0.8,"duration":1,"name":"secret",
         "text":{"content":"secret","color":"#123abc","fontFamily":"Inter","fontSize":0.125,"runs":[{"content":"private"}]}},
        {"kind":"audio","trackId":"overlay","start":0.5,"duration":2,"volume":0.65,"path":"voice.wav"}
        ]}]}""")

    @Test fun stripsMediaAndTextButPreservesLayout() {
        val wire = codec.encode(document).wire
        assertTrue(wire.matches(Regex("[0-9,.-]+")))
        val recipe = codec.decode(wire)
        assertEquals(1, recipe.pictures.size)
        assertEquals(0.65, recipe.audio.single().getDouble("volume"), 0.00001)
        assertEquals(1.25, recipe.pictures.single().getJSONArray("keys").getJSONObject(0).getDouble("value"), 0.0)
        val title = recipe.clips[1]
        assertEquals(0.8, title.getDouble("start"), 0.00001)
        assertEquals("T2", title.getString("trackId"))
        val style = title.getJSONObject("text")
        assertEquals("Your text", style.getString("content"))
        assertEquals("#123abc", style.getString("color"))
        assertEquals("Inter", style.getString("fontFamily"))
        assertFalse(recipe.clips.toString().contains("private"))
        assertFalse(style.has("runs"))
        val clips = document.getJSONArray("timelines").getJSONObject(0).getJSONArray("clips")
        clips.getJSONObject(1).getJSONObject("text").put("content","different")
        clips.getJSONObject(0).put("mediaId","different")
        assertEquals(wire, codec.encode(document).wire)
    }

    @Test fun rejectsUntrustedInputs() {
        val wire = codec.encode(document).wire
        listOf(wire + ",1", wire.dropLast(5), "1".repeat(48001), "https://example.com/private.jpg",
            "99999999," + wire.substringAfter(',')).forEach { assertTrue(runCatching { codec.decode(it) }.isFailure) }
    }
}
