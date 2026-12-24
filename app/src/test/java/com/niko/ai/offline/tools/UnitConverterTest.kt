package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitConverterTest {

    @Test fun lengthKmToMiles() {
        assertEquals(3.1069, UnitConverter.convert(5.0, "km", "mil")!!, 0.001)
    }

    @Test fun celsiusToFahrenheit() {
        assertEquals(212.0, UnitConverter.convert(100.0, "santigrat", "fahrenheit")!!, 0.0001)
        assertEquals(32.0, UnitConverter.convert(0.0, "celsius", "fahrenheit")!!, 0.0001)
    }

    @Test fun kelvinToCelsius() {
        assertEquals(0.0, UnitConverter.convert(273.15, "kelvin", "santigrat")!!, 0.0001)
    }

    @Test fun massKiloToPound() {
        assertEquals(2.2046, UnitConverter.convert(1.0, "kg", "libre")!!, 0.001)
    }

    @Test fun dataMbToKb() {
        assertEquals(1024.0, UnitConverter.convert(1.0, "mb", "kb")!!, 0.0001)
    }

    @Test fun differentDimensionsOrUnknownReturnNull() {
        assertNull(UnitConverter.convert(1.0, "km", "kg"))
        assertNull(UnitConverter.convert(1.0, "km", "meczhul"))
    }
}
