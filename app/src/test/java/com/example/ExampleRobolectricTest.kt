package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.invoice.InvoicePdfGenerator
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("مدير الورشة", appName)
  }

  @Test
  fun `watermark converter makes navy background transparent and preserves subtle emblem`() {
    val src = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(17, 39, 60)) // solid navy background
    // Bright orange accent pixels in the center representing the emblem
    for (x in 15..25) {
      for (y in 15..25) {
        src.setPixel(x, y, Color.rgb(232, 93, 4))
      }
    }

    val watermark = InvoicePdfGenerator.createSubtleWatermarkBitmap(src, 40)
    assertNotNull(watermark)
    // Corner and navy background should be completely transparent
    assertEquals(0, Color.alpha(watermark!!.getPixel(0, 0)))
    assertEquals(0, Color.alpha(watermark.getPixel(5, 5)))
    // Center emblem pixel should have subtle non-blocking opacity (<= 25/255)
    val centerAlpha = Color.alpha(watermark.getPixel(20, 20))
    assertTrue("Expected subtle alpha in 1..25, got $centerAlpha", centerAlpha in 1..25)
  }

  @Test
  fun `buildSharePdfIntent creates chooser without restricted wording`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val dummyPdf = File(exportsDir, "invoice_WO_1.pdf").apply { writeText("pdf") }
    val pdfUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dummyPdf)
    val intent = InvoicePdfGenerator.buildSharePdfIntent(
      context = context,
      pdfUri = pdfUri,
      orderCode = "WO-1",
      workshopName = "ورشة الإتقان"
    )
    assertEquals(Intent.ACTION_CHOOSER, intent.action)
    val inner = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
    assertNotNull(inner)
    val subject = inner?.getStringExtra(Intent.EXTRA_SUBJECT) ?: ""
    assertTrue(subject.contains("WO-1"))
    assertTrue(!subject.contains("احتراف"))
  }
}
