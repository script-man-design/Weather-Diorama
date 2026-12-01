package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
    assertEquals("Weather Diorama", appName)
  }

  @Test
  fun `verify app version is noclio_userdelta 2_0`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appVersion = context.getString(R.string.app_version)
    assertEquals("noclio_userdelta 2.0", appVersion)
    assertEquals("noclio_userdelta 2.0", BuildConfig.VERSION_NAME)
  }
}
