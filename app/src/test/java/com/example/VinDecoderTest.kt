package com.example

import com.example.util.VinDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VinDecoderTest {

    @Test
    fun decode_hyundaiAndFordVins_extractsMakeRegionAndYear() {
        // Hyundai Sonata 2022 ('N' at 10th char)
        val hyundai = VinDecoder.decode("kmhfh41c5na123456")
        assertNotNull(hyundai)
        assertTrue(hyundai!!.isValidLength)
        assertTrue(hyundai.manufacturerArabic.contains("هيونداي"))
        assertEquals("كوريا الجنوبية", hyundai.regionArabic)
        assertEquals(2022, hyundai.modelYear)

        // Ford Explorer 2024 ('R' at 10th char)
        val fordExplorer = VinDecoder.decode("1FM5K8D8XRGA00001")
        assertNotNull(fordExplorer)
        assertTrue(fordExplorer!!.isValidLength)
        assertTrue(fordExplorer.manufacturerArabic.contains("فورد"))
        assertEquals("أمريكا الشمالية", fordExplorer.regionArabic)
        assertEquals(2024, fordExplorer.modelYear)

        // Ford Taurus/Fusion Mexico ('L' at 10th char -> 2020)
        val fordFusion = VinDecoder.decode("3FA6P0HD1LR100200")
        assertNotNull(fordFusion)
        assertTrue(fordFusion!!.isValidLength)
        assertTrue(fordFusion.manufacturerArabic.contains("فورد"))
        assertEquals("المكسيك", fordFusion.regionArabic)
        assertEquals(2020, fordFusion.modelYear)
    }

    @Test
    fun decode_shortOrInvalidChars_handlesGracefully() {
        assertNull(VinDecoder.decode("KM"))

        val withForbiddenLetters = VinDecoder.decode("KMHFH41C5IOQ23456")
        assertNotNull(withForbiddenLetters)
        assertFalse(withForbiddenLetters!!.isValidLength)

        val partial = VinDecoder.decode("1FTFW1E")
        assertNotNull(partial)
        assertFalse(partial!!.isValidLength)
        assertNull(partial.modelYear)
        assertTrue(partial.manufacturerArabic.contains("فورد"))
    }
}
