package com.ownwave.app

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.ownwave.app.widget.AFTER
import com.ownwave.app.widget.ART
import com.ownwave.app.widget.ARTIST
import com.ownwave.app.widget.BEFORE
import com.ownwave.app.widget.LINE
import com.ownwave.app.widget.LyricsWidget
import com.ownwave.app.widget.PLAYING
import com.ownwave.app.widget.SEP
import com.ownwave.app.widget.TITLE
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real home-screen widget (via Glance's RemoteViews) at several sizes. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class WidgetScreenshotTest {
    private val lines = listOf(
        "City lights are bleeding through the rain", "I keep your number but I never call",
        "Neon signs that spell out your name", "Painted shadows dancing on the wall",
        "And we were running, running out of time", "Under the static of a midnight sky",
        "Hold on, hold on", "Neon rain is falling down tonight", "Wash away the reasons why we fight",
        "Hold on, hold on", "Every color fading into one",
    )

    private fun shot(name: String, w: Int, h: Int) = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<OwnWaveApp>()
        // sample cover + background gradient, as WidgetSync would save them
        val art = ScreenshotTest.art(ScreenshotTest.sampleLibrary.albums[0].art)!!.let { android.graphics.Bitmap.createBitmap(it.width, it.height, Bitmap.Config.ARGB_8888).also { b -> android.graphics.Canvas(b).drawBitmap(it.asAndroidBitmap(), 0f, 0f, null) } }
        File(ctx.filesDir, "widget_art.png").outputStream().use { art.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val bg = Bitmap.createBitmap(8, 256, Bitmap.Config.ARGB_8888)
        for (y in 0 until 256) { val t = y / 255f; val c = android.graphics.Color.rgb((92 * (1 - t) + 18 * t).toInt(), (40 * (1 - t) + 18 * t).toInt(), (22 * (1 - t) + 18 * t).toInt()); for (x in 0 until 8) bg.setPixel(x, y, c) }
        File(ctx.filesDir, "widget_bg.png").outputStream().use { bg.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val state = mutablePreferencesOf(
            TITLE to "Neon Rain", ARTIST to "Static Youth", PLAYING to true, ART to 1L,
            BEFORE to lines.subList(2, 5).joinToString(SEP), LINE to lines[5], AFTER to lines.drop(6).joinToString(SEP),
        )
        val widget = LyricsWidget()
        val result = GlanceRemoteViews().compose(ctx, DpSize(w.dp, h.dp), state) { widget.Content() }
        val density = ctx.resources.displayMetrics.density
        val host = FrameLayout(ctx).apply { setBackgroundColor(0xFF2B1A3A.toInt()); setPadding(24, 24, 24, 24) }
        val view: View = result.remoteViews.apply(ctx, host)
        host.addView(view, ViewGroup.LayoutParams((w * density).toInt(), (h * density).toInt()))
        host.measure(View.MeasureSpec.makeMeasureSpec((w * density).toInt() + 48, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((h * density).toInt() + 48, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, host.measuredWidth, host.measuredHeight)
        val out = Bitmap.createBitmap(host.measuredWidth, host.measuredHeight, Bitmap.Config.ARGB_8888)
        host.draw(android.graphics.Canvas(out))
        out.captureRoboImage("../docs/screenshots/$name.png")
    }

    @Test fun widgetSmall() = shot("w1_widget_small", 180, 80)
    @Test fun widgetWide() = shot("w2_widget_wide", 340, 170)
    @Test fun widgetBig() = shot("w3_widget_big", 340, 360)
}
