package com.example.util

data class DecodedVinInfo(
    val normalizedVin: String,
    val isValidLength: Boolean,
    val manufacturerArabic: String,
    val regionArabic: String,
    val modelYear: Int?
) {
    val summaryLabel: String
        get() = buildString {
            append(manufacturerArabic)
            if (modelYear != null) {
                append(" ")
                append(modelYear)
            }
        }
}

/**
 * Pure offline 17-character ISO 3779 VIN decoder tailored for Hyundai, Ford, and popular Gulf/global makes.
 */
object VinDecoder {

    private val yearCodeMap = mapOf(
        'A' to 2010, 'B' to 2011, 'C' to 2012, 'D' to 2013, 'E' to 2014,
        'F' to 2015, 'G' to 2016, 'H' to 2017, 'J' to 2018, 'K' to 2019,
        'L' to 2020, 'M' to 2021, 'N' to 2022, 'P' to 2023, 'R' to 2024,
        'S' to 2025, 'T' to 2026, 'V' to 2027, 'W' to 2028, 'X' to 2029,
        'Y' to 2030, '1' to 2001, '2' to 2002, '3' to 2003, '4' to 2004,
        '5' to 2005, '6' to 2006, '7' to 2007, '8' to 2008, '9' to 2009
    )

    private val wmiExact = mapOf(
        // Hyundai / Kia / Genesis
        "KMH" to "هيونداي (كوريا)",
        "KM8" to "هيونداي SUV",
        "KMF" to "هيونداي تجاري",
        "5NP" to "هيونداي (أمريكا)",
        "5NM" to "هيونداي SUV (أمريكا)",
        "3H3" to "هيونداي",
        "NLH" to "هيونداي (تركيا)",
        "TMA" to "هيونداي (أوروبا)",
        "MAL" to "هيونداي (الهند)",
        "KNA" to "كيا",
        "KND" to "كيا SUV",
        "5XY" to "كيا (أمريكا)",
        "KMT" to "جينيسيس",
        // Ford / Lincoln / Mercury
        "1FA" to "فورد (أمريكا)",
        "1FB" to "فورد باص",
        "1FC" to "فورد",
        "1FD" to "فورد شاحنات",
        "1FM" to "فورد SUV / إكسبلورر / إكسبديشن",
        "1FT" to "فورد بيك أب (F-Series)",
        "1F1" to "فورد SUV",
        "1F6" to "فورد",
        "2FA" to "فورد (كندا)",
        "2FM" to "فورد إدج / SUV",
        "3FA" to "فورد فيوجن / توروس",
        "WF0" to "فورد (أوروبا)",
        "6FP" to "فورد (أستراليا)",
        "1LN" to "لينكولن",
        "5LM" to "لينكولن SUV",
        "2LM" to "لينكولن",
        "3LN" to "لينكولن",
        // Toyota / Lexus
        "JTD" to "تويوتا",
        "JTE" to "تويوتا SUV",
        "JTJ" to "لكزس SUV",
        "JTH" to "لكزس",
        "4T1" to "تويوتا كامري (أمريكا)",
        "6T1" to "تويوتا (أستراليا)",
        "MR0" to "تويوتا هايلكس",
        // Nissan / Infiniti
        "JN1" to "نيسان",
        "JN8" to "نيسان باترول / SUV",
        "1N4" to "نيسان ألتيما",
        "JNK" to "إنفينيتي",
        // GM / Chevrolet / GMC / Cadillac
        "1G1" to "شيفروليه",
        "1GC" to "شيفروليه شاحنات",
        "1GN" to "شيفروليه تاهو / SUV",
        "1GT" to "جي إم سي",
        "1GK" to "جي إم سي يوكون / SUV",
        "2G1" to "شيفروليه",
        // Honda / Mazda / Mitsubishi / German
        "JHM" to "هوندا",
        "1HG" to "هوندا أكورد",
        "JM1" to "مازدا",
        "JA3" to "ميتسوبيشي",
        "WBA" to "بي إم دبليو",
        "WDB" to "مرسيدس بنز",
        "WDD" to "مرسيدس بنز",
        "WAU" to "أودي",
        "WVW" to "فولكس فاجن"
    )

    fun decode(rawVin: String): DecodedVinInfo? {
        val vin = rawVin.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (vin.length < 3) return null

        val wmi = vin.substring(0, 3)
        val manufacturer = wmiExact[wmi] ?: when {
            wmi.startsWith("KM") || wmi.startsWith("5N") -> "هيونداي / كيا"
            wmi.startsWith("1F") || wmi.startsWith("2F") || wmi.startsWith("3F") || wmi.startsWith("WF") -> "فورد"
            wmi.startsWith("JT") || wmi.startsWith("4T") || wmi.startsWith("5T") -> "تويوتا / لكزس"
            wmi.startsWith("JN") || wmi.startsWith("1N") -> "نيسان"
            wmi.startsWith("1G") || wmi.startsWith("2G") || wmi.startsWith("3G") -> "جنرال موتورز"
            else -> "مركبة ($wmi)"
        }

        val region = when (vin[0]) {
            '1', '4', '5' -> "أمريكا الشمالية"
            '2' -> "كندا"
            '3' -> "المكسيك"
            '6' -> "أستراليا"
            'J' -> "اليابان"
            'K' -> "كوريا الجنوبية"
            'M', 'N', 'P' -> "آسيا"
            'S', 'T', 'V', 'W', 'Z' -> "أوروبا"
            else -> "دولي"
        }

        val year = if (vin.length >= 10) {
            val code = vin[9]
            val baseYear = yearCodeMap[code]
            // Modern workshops mostly service 2000-2030; adjust letter codes if 1980-2000 vs 2010-2030
            baseYear
        } else null

        val isValid = vin.length == 17 && !vin.contains('I') && !vin.contains('O') && !vin.contains('Q')

        return DecodedVinInfo(
            normalizedVin = vin,
            isValidLength = isValid,
            manufacturerArabic = manufacturer,
            regionArabic = region,
            modelYear = year
        )
    }
}
