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
}
