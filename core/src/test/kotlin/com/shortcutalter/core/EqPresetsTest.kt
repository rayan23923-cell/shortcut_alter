package com.shortcutalter.core

import com.shortcutalter.core.audio.EqPreset
import com.shortcutalter.core.audio.SoundFxSettings
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class EqPresetsTest {
    @Test fun referenceBandsGetTheShapeExactly() {
        assertContentEquals(EqPreset.ROCK.shape, EqPreset.ROCK.levelsFor(EqPreset.REFERENCE_HZ, -1500, 1500))
    }

    @Test fun otherBandsAreInterpolatedAndClamped() {
        val l = EqPreset.BASS.levelsFor(intArrayOf(30, 120, 20000), -300, 600)
        assertEquals(600, l[0]) // 800 clamped
        assertEquals(true, l[1] in 500..800)
        assertEquals(100, l[2])
    }

    @Test fun boostPercent() {
        assertEquals(750, SoundFxSettings.boostFromPercent(50))
        assertEquals(50, SoundFxSettings(boostMb = 750).boostPercent)
        assertEquals(1500, SoundFxSettings.boostFromPercent(400))
    }
}
