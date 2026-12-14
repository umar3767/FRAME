package com.frame.eclipse

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IdentityTest {
    @Test fun launcherAndMonochromePreserveTheDSilhouetteInsideTheAdaptiveSafeZone() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val launcher = context.getDrawable(R.mipmap.frame) as AdaptiveIconDrawable
        assertNotNull(launcher.foreground)
        if (Build.VERSION.SDK_INT >= 33) assertNotNull(launcher.monochrome)
        for (size in listOf(24, 32, 48, 64, 108)) {
            fun render(id: Int): IntArray {
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                try {
                    requireNotNull(context.getDrawable(id)).mutate().apply {
                        setBounds(0, 0, size, size)
                        draw(Canvas(bitmap))
                    }
                    return IntArray(size * size).also { bitmap.getPixels(it, 0, size, 0, 0, size, size) }
                } finally { bitmap.recycle() }
            }
            val satin = render(R.drawable.frame_mark)
            val mono = render(R.drawable.frame_monochrome)
            var union = 0
            var intersection = 0
            for (i in satin.indices) {
                val color = Color.alpha(satin[i]) >= 128
                val solid = Color.alpha(mono[i]) >= 128
                if (!color && !solid) continue
                union++
                if (color && solid) intersection++
                val x = (i % size + .5) * 108 / size - 54
                val y = (i / size + .5) * 108 / size - 54
                assertTrue("D clipped by safe circle at ${size}px", x*x + y*y <= 33*33)
            }
            assertTrue(union > size * size * .06)
            assertTrue(intersection.toDouble() / union > .90)
            if (size == 108) {
                assertTrue(Color.alpha(mono[55 * size + 58]) > 200) // separate play face
                assertEquals(0, Color.alpha(mono[55 * size + 51])) // gap between the two forms
            }
        }
    }

    @Test fun adaptiveForegroundFitsLauncherMasksAtSmallSizes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val sizes = listOf(24, 32, 48, 64)
        val grid = Bitmap.createBitmap(4 * 80, 6 * 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(grid)
        val launcher = context.getDrawable(R.mipmap.frame) as AdaptiveIconDrawable
        val drawable = requireNotNull(launcher.foreground).mutate()
        // Android's 108dp adaptive layers extend 18dp beyond the 72dp mask on each side.
        for ((column, side) in sizes.withIndex()) {
            val inset = side / 4
            drawable.setBounds(-inset, -inset, side + inset, side + inset)
            val mark = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            drawable.draw(Canvas(mark))
            for (row in 0..5) {
                val light = row < 3
                val x = column * 80
                val y = row * 80
                canvas.save()
                canvas.clipRect(x, y, x + 80, y + 80)
                canvas.drawColor(if (light) Color.WHITE else Color.BLACK)
                canvas.translate(x + (80 - side) / 2f, y + (80 - side) / 2f)
                val outline = android.graphics.Path().apply {
                    val extent = side.toFloat()
                    val center = extent / 2
                    val clockwise = android.graphics.Path.Direction.CW
                    when (row % 3) {
                        0 -> addCircle(center, center, center, clockwise)
                        1 -> {
                            moveTo(center, 0f)
                            cubicTo(extent, 0f, extent, 0f, extent, center)
                            cubicTo(extent, extent, extent, extent, center, extent)
                            cubicTo(0f, extent, 0f, extent, 0f, center)
                            cubicTo(0f, 0f, 0f, 0f, center, 0f)
                            close()
                        }
                        else -> addRect(0f, 0f, extent, extent, clockwise)
                    }
                }
                canvas.clipPath(outline)
                val background = requireNotNull(launcher.background)
                background.setBounds(-inset, -inset, side + inset, side + inset)
                background.draw(canvas)
                canvas.drawBitmap(mark, 0f, 0f, null)
                canvas.restore()
                val allowed = android.graphics.Region().apply {
                    setPath(outline, android.graphics.Region(0, 0, side, side))
                }
                for (px in 0 until side) for (py in 0 until side) {
                    if (Color.alpha(mark.getPixel(px, py)) >= 128) {
                        assertTrue("Mask $row clips D at ${side}px", allowed.contains(px, py))
                    }
                }
            }
            mark.recycle()
        }
        val target = java.io.File(context.getExternalFilesDir(null), "launcher-masks.png")
        target.outputStream().use { check(grid.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        grid.recycle()
        val device = androidx.test.uiautomator.UiDevice.getInstance(instrumentation)
        device.executeShellCommand("mkdir -p /sdcard/Download/frame-qa")
        device.executeShellCommand("cp ${target.path} /sdcard/Download/frame-qa/launcher-masks.png")
    }
}
