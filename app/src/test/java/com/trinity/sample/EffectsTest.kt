package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.domain.engine.Effects
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.screens.EffectGroup
import com.trinity.sample.ui.screens.TransitionGroup
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EffectsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun preset(type: GlEffectType) = EffectPreset(type.ordinal, type.name, type.name, type.folderKey, "", effectType = type)
    private val snow = preset(GlEffectType.SNOW)
    private val rain = preset(GlEffectType.RAIN)

    @Test
    fun `the shaders know every effect`() {
        val header = File("src/main/cpp/engine/compositor.h").readText()
        assertEquals(GlEffectType.entries.size - 1, Regex("kLastEffect = (\\d+)").find(header)!!.groupValues[1].toInt())
        val shaders = File("src/main/cpp/engine/shaders.h").readText().substringAfter("kEffectShader[]").substringBefore(")\";")
        val kinds = Regex("KIND == (\\d+)").findAll(shaders).map { it.groupValues[1].toInt() }.toList()
        assertEquals((1 until GlEffectType.entries.size).toList(), kinds)
    }

    @Test
    fun `the shaders know every transition and each is in one group`() {
        val header = File("src/main/cpp/engine/compositor.h").readText()
        assertEquals(TransitionPreset.entries.size - 1, Regex("kLastTransition = (\\d+)").find(header)!!.groupValues[1].toInt())
        assertEquals(TransitionPreset.entries.toList(), TransitionGroup.entries.flatMap { it.kinds.toList() }.sorted())
        TransitionPreset.entries.drop(1).forEach { assertTrue(it.name, it.durationMs in 300..1000) }
    }

    @Test
    fun `every effect is in one group and has its own key`() {
        assertEquals(GlEffectType.entries.toSet() - GlEffectType.NONE, EffectGroup.entries.flatMap { it.types.toList() }.toSet())
        assertEquals(GlEffectType.entries.size - 1, EffectGroup.entries.sumOf { it.types.size })
        GlEffectType.entries.forEach { assertEquals(it, GlEffectType.fromFolder("effect/${it.folderKey}")) }
    }

    @Test
    fun `an effect goes in at the playhead and a second choice changes it`() {
        val one = Effects.choose(EditorSnapshot(), 1000, snow, 1000L to 3200L)
        assertEquals(1000L to 3200L, one.appliedEffects.single().let { it.startMs to it.endMs })
        val weak = one.copy(appliedEffects = one.appliedEffects.map { it.copy(strength = 0.4f) })
        val two = Effects.choose(weak, 2000, rain, 2000L to 4200L)
        assertEquals(weak.appliedEffects.single().copy(preset = rain), two.appliedEffects.single())
    }

    @Test
    fun `it ends where the next effect starts`() {
        val later = EffectSegment(id = "later", preset = rain, startMs = 2000, endMs = 4000)
        val p = Effects.choose(EditorSnapshot(appliedEffects = listOf(later)), 500, snow, 500L to 2700L)
        assertEquals(500L to 2000L, p.appliedEffects.last().let { it.startMs to it.endMs })
        // Too close to the next one to be seen before it.
        val close = Effects.choose(EditorSnapshot(appliedEffects = listOf(later)), 1900, snow, 1900L to 4100L)
        assertEquals(1900L to 4100L, close.appliedEffects.last().let { it.startMs to it.endMs })
    }

    @Test
    fun `the last effect is the one that is on, and its end is not part of it`() {
        val a = EffectSegment(id = "a", preset = snow, startMs = 0, endMs = 2000)
        val b = EffectSegment(id = "b", preset = rain, startMs = 1000, endMs = 3000)
        val p = EditorSnapshot(appliedEffects = listOf(a, b))
        assertEquals("a", Effects.at(p, 999)?.id)
        assertEquals("b", Effects.at(p, 1500)?.id)
        assertNull(Effects.at(p, 3000))
    }

    @Test
    fun `the strength reaches the picture`() {
        val clip = MediaClip(id = "c", path = "/v.mp4", displayName = "c", durationMs = 5000)
        val p = EditorSnapshot(clips = listOf(clip), appliedEffects = listOf(EffectSegment(preset = snow, startMs = 0, endMs = 2000, strength = 0.3f)))
        val look = Scene(p, emptyList()).at(500.0).first().layer.look
        assertEquals(GlEffectType.SNOW.ordinal, look.effect)
        assertEquals(0.3f, look.effectStrength, 0f)
    }

    private fun load(effects: String): List<EffectSegment> = runBlocking {
        val repo = JsonDraftRepository(folder.newFolder("drafts"), folder.newFolder("exports"))
        repo.listDrafts()
        File(folder.root, "drafts/old.json").writeText(
            """{"id":"old","title":"Old","updatedAtMs":1,"snapshot":{
              "clips":[{"id":"c","path":"/v.mp4","displayName":"c","durationMs":10000,"trimStartMs":0,"trimEndMs":10000,"speed":1.0}],
              "appliedEffects":$effects}}"""
        )
        repo.listDrafts().single().snapshot.appliedEffects
    }

    @Test
    fun `effects of older projects keep their full strength`() {
        val old = load(
            """[{"id":"e","preset":{"id":11,"name":"Glitch","effectName":"Glitch","assetFolder":"effect/skinNeedling","colorHex":"#CC23BDB1",
              "effectType":"GLITCH","splitCount":1},"startMs":100,"endMs":2300},
              {"id":"f","preset":{"id":2,"name":"2-Split","effectName":"SplitScreen","assetFolder":"effect/twoScreen","colorHex":"#cce77e86"},"startMs":2300,"endMs":4000}]"""
        )
        assertEquals(listOf(GlEffectType.GLITCH, GlEffectType.SPLIT_2), old.map { it.preset.effectType })
        assertEquals(listOf(1f, 1f), old.map { it.strength })
        assertEquals(100L to 2300L, old.first().let { it.startMs to it.endMs })
    }

    @Test
    fun `an impossible strength is put right`() {
        val preset = """{"id":25,"name":"Snow","effectName":"Snow","assetFolder":"effect/snow","colorHex":"","effectType":"SNOW"}"""
        assertEquals(
            listOf(1f, 0f, 1f),
            load("""[{"id":"a","preset":$preset,"startMs":0,"endMs":9,"strength":7},{"id":"b","preset":$preset,"startMs":0,"endMs":9,"strength":-2},
              {"id":"c","preset":$preset,"startMs":0,"endMs":9,"strength":"NaN"}]""").map { it.strength }
        )
    }
}
