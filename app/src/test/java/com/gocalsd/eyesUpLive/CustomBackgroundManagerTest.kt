package com.gocalsd.eyesUpLive

import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.settings.GhostSize
import com.gocalsd.eyesUpLive.wallpaper.CropBounds
import com.gocalsd.eyesUpLive.wallpaper.CustomBackgroundManager
import com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomBackgroundManagerTest {

    @Test
    fun blurRadiusForIntensity_zeroAndTinyReturnZero() {
        assertEquals(0, CustomBackgroundManager.blurRadiusForIntensity(-0.5f))
        assertEquals(0, CustomBackgroundManager.blurRadiusForIntensity(0f))
        assertEquals(0, CustomBackgroundManager.blurRadiusForIntensity(0.01f))
    }

    @Test
    fun blurRadiusForIntensity_increasesMonotonicallyAndClampsAtMax() {
        val low = CustomBackgroundManager.blurRadiusForIntensity(0.15f)
        val mid = CustomBackgroundManager.blurRadiusForIntensity(0.5f)
        val high = CustomBackgroundManager.blurRadiusForIntensity(1.0f)
        val clamped = CustomBackgroundManager.blurRadiusForIntensity(2.5f)

        assertTrue("Expected positive radius at 15%, got $low", low >= 1)
        assertTrue("Expected mid ($mid) > low ($low)", mid > low)
        assertTrue("Expected high ($high) > mid ($mid)", high > mid)
        assertEquals(high, clamped)
    }

    @Test
    fun computeCenterCropBounds_landscapeIntoPortraitCropsHorizontally() {
        // 2000x1000 (2:1) into 1080x2160 (1:2) -> target src width = 500, centered at [750, 1250]
        val bounds = CustomBackgroundManager.computeCenterCropBounds(
            srcWidth = 2000,
            srcHeight = 1000,
            dstWidth = 1080f,
            dstHeight = 2160f,
        )
        assertEquals(CropBounds(left = 750, top = 0, right = 1250, bottom = 1000), bounds)
    }

    @Test
    fun computeCenterCropBounds_portraitIntoLandscapeCropsVertically() {
        // 1000x2000 (1:2) into 2000x1000 (2:1) -> target src height = 500, centered at [750, 1250]
        val bounds = CustomBackgroundManager.computeCenterCropBounds(
            srcWidth = 1000,
            srcHeight = 2000,
            dstWidth = 2000f,
            dstHeight = 1000f,
        )
        assertEquals(CropBounds(left = 0, top = 750, right = 1000, bottom = 1250), bounds)
    }

    @Test
    fun computeCenterCropBounds_matchingAspectUsesFullImage() {
        val bounds = CustomBackgroundManager.computeCenterCropBounds(
            srcWidth = 1080,
            srcHeight = 1920,
            dstWidth = 540f,
            dstHeight = 960f,
        )
        assertEquals(CropBounds(left = 0, top = 0, right = 1080, bottom = 1920), bounds)
    }

    @Test
    fun blurPixels_preservesSolidColorAndOpaqueAlpha() {
        val width = 16
        val height = 16
        val solidColor = 0xff3a7bd5.toInt()
        val pixels = IntArray(width * height) { solidColor }

        CustomBackgroundManager.blurPixels(pixels, width, height, radius = 4)

        for (px in pixels) {
            assertEquals(0xff, (px ushr 24) and 0xff)
            assertEquals(solidColor, px)
        }
    }

    @Test
    fun blurPixels_softensSharpEdgeIntoGradient() {
        val width = 32
        val height = 16
        val black = 0xff000000.toInt()
        val white = 0xffffffff.toInt()
        val pixels = IntArray(width * height) { idx ->
            val x = idx % width
            if (x < width / 2) black else white
        }

        CustomBackgroundManager.blurPixels(pixels, width, height, radius = 4)

        val midRow = (height / 2) * width
        val farLeftRed = (pixels[midRow + 0] ushr 16) and 0xff
        val seamLeftRed = (pixels[midRow + width / 2 - 1] ushr 16) and 0xff
        val seamRightRed = (pixels[midRow + width / 2] ushr 16) and 0xff
        val farRightRed = (pixels[midRow + width - 1] ushr 16) and 0xff

        assertTrue("Far left ($farLeftRed) should stay dark", farLeftRed < 20)
        assertTrue("Seam left ($seamLeftRed) should be brightened by blur", seamLeftRed in 60..145)
        assertTrue("Seam right ($seamRightRed) should be darkened by blur", seamRightRed in 110..195)
        assertTrue("Far right ($farRightRed) should stay bright", farRightRed > 235)
        assertTrue("Gradient should increase across seam", seamLeftRed < seamRightRed)
    }

    @Test
    fun blurPixels_zeroRadiusOrTinyGridIsNoOp() {
        val original = intArrayOf(0xff112233.toInt(), 0xff445566.toInt(), 0xff778899.toInt(), 0xffaabbcc.toInt())
        val copy = original.copyOf()

        CustomBackgroundManager.blurPixels(copy, width = 2, height = 2, radius = 0)
        assertTrue(original.contentEquals(copy))

        val single = intArrayOf(0xff123456.toInt())
        CustomBackgroundManager.blurPixels(single, width = 1, height = 1, radius = 3)
        assertEquals(0xff123456.toInt(), single[0])
    }

    @Test
    fun ghostSettings_customBackgroundDefaultsAndFlag() {
        val defaults = GhostSettings()
        assertFalse(defaults.hasCustomBackground)
        assertFalse(defaults.backgroundBlurEnabled)
        assertEquals(GhostSettings.DEFAULT_BACKGROUND_BLUR_INTENSITY, defaults.backgroundBlurIntensity, 0.0001f)

        assertFalse(defaults.copy(customBackgroundPath = "   ").hasCustomBackground)
        assertTrue(defaults.copy(customBackgroundPath = "/data/user/0/app/files/custom_background.jpg").hasCustomBackground)
    }

    @Test
    fun shouldRenderFrame_pacesEvenlyAcross60Hz90HzAnd120Hz() {
        val base = 1_000_000_000L
        // First frame always renders
        assertTrue(GhostWallpaperService.shouldRenderFrame(base, 0L))

        // 60Hz (~16.67ms): renders every VSYNC
        val vsync60 = 16_666_667L
        assertTrue(GhostWallpaperService.shouldRenderFrame(base + vsync60, base))

        // 90Hz (~11.11ms): renders every VSYNC
        val vsync90 = 11_111_111L
        assertTrue(GhostWallpaperService.shouldRenderFrame(base + vsync90, base))

        // 120Hz (~8.33ms): skips odd VSYNC, renders every 2nd VSYNC (60 FPS)
        val vsync120 = 8_333_333L
        assertFalse(GhostWallpaperService.shouldRenderFrame(base + vsync120, base))
        assertTrue(GhostWallpaperService.shouldRenderFrame(base + vsync120 * 2, base))
    }

    @Test
    fun ghostSize_preservesDefaultAndIncreasesMonotonically() {
        assertEquals(GhostSize.MEDIUM, GhostSettings().ghostSize)
        assertEquals(0.105f, GhostSize.MEDIUM.radiusFraction, 0.0001f)

        val fractions = GhostSize.entries.map { it.radiusFraction }
        for (i in 1 until fractions.size) {
            assertTrue(
                "Expected ${GhostSize.entries[i]} (${fractions[i]}) > ${GhostSize.entries[i - 1]} (${fractions[i - 1]})",
                fractions[i] > fractions[i - 1],
            )
        }
    }
}
