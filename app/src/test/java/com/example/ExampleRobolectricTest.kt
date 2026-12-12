package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.DeviceVideoCapabilityDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Vexora Studio`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Vexora Studio", appName)
  }

  @Test
  fun `bitrate recommendation scales monotonically with resolution and fps`() {
    val hd30 = DeviceVideoCapabilityDetector.recommendedBitrateMbps("1080p", 30, 120)
    val hd90 = DeviceVideoCapabilityDetector.recommendedBitrateMbps("1080p", 90, 120)
    val uhd4k = DeviceVideoCapabilityDetector.recommendedBitrateMbps("4K", 40, 120)
    val uhd8k = DeviceVideoCapabilityDetector.recommendedBitrateMbps("8K", 30, 160)

    assertTrue(hd90 > hd30)
    assertTrue(uhd4k >= hd90)
    assertTrue(uhd8k > uhd4k)
  }

  @Test
  fun `default web client id resolver works cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val clientId = com.example.auth.resolveDefaultWebClientId(context)
    assertTrue(clientId == null || clientId.contains(".apps.googleusercontent.com"))
  }
}
