package com.gocalsd.eyesUpLive

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gocalsd.eyesUpLive.retina.GhostEye
import com.gocalsd.eyesUpLive.shell.ClassicGhostShell

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun verticalPlatesNodInwardWithoutCoveringTheEyeCenter() {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = PointF(200f, 200f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shell = ClassicGhostShell()
        val eye = GhostEye()

        for ([restPhase, peakPhase, sampleY] in listOf(
            Triple(0.375f, 0.11f, 88), Triple(0.12f, 0.59f, 328)
        )) {
            bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
            eye.draw(canvas, center, 80f, paint, PointF(), phase = 0f)
            shell.drawForeground(canvas, center, 80f, paint, shimmer = 0f, motionPhase = restPhase)
            val restPixel = bitmap.getPixel(200, sampleY)

            bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
            eye.draw(canvas, center, 80f, paint, PointF(), phase = 0f)
            val centerPixel = bitmap.getPixel(200, 200)
            shell.drawForeground(canvas, center, 80f, paint, shimmer = 0f, motionPhase = peakPhase)
            assertNotEquals("Plate should nod inward at phase $peakPhase", restPixel, bitmap.getPixel(200, sampleY))
            assertEquals("Eye center should remain visible at phase $peakPhase", centerPixel, bitmap.getPixel(200, 200))
        }
    }

    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.gocalsd.eyesUpLive", appContext.packageName)
    }
}