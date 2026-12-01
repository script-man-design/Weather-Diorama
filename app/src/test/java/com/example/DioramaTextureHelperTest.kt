package com.example

import com.example.util.DioramaTextureHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DioramaTextureHelperTest {

    @Test
    fun createCityGroundBitmap_generatesValidDaytimeBitmap() {
        val bitmap = DioramaTextureHelper.createCityGroundBitmap("Tokyo", isDay = true)
        assertNotNull(bitmap)
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)
    }

    @Test
    fun createCityGroundBitmap_generatesValidNighttimeBitmap() {
        val bitmap = DioramaTextureHelper.createCityGroundBitmap("London", isDay = false)
        assertNotNull(bitmap)
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)
    }

    @Test
    fun createCityGroundBitmap_handlesCustomAndRiverCities() {
        val cairoBmp = DioramaTextureHelper.createCityGroundBitmap("Cairo", isDay = true)
        val sydneyBmp = DioramaTextureHelper.createCityGroundBitmap("Sydney", isDay = true)
        val customBmp = DioramaTextureHelper.createCityGroundBitmap("CustomCity", isDay = false)

        assertNotNull(cairoBmp)
        assertNotNull(sydneyBmp)
        assertNotNull(customBmp)
    }
}
