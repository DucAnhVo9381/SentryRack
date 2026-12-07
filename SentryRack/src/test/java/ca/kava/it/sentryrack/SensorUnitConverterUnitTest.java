// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import org.junit.Test;
import java.util.List;

import ca.kava.it.sentryrack.view.SensorUnitConverter;
import ca.kava.it.sentryrack.view.SensorUnitConverter.Sensor;
import ca.kava.it.sentryrack.view.SensorUnitConverter.Unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import static org.junit.Assert.assertTrue;
import java.util.Locale;

/**
 * JUnit tests for SensorUnitConverter (Deliverable 5 #18 a, b).
 * Checks the unit conversion, rounding and formatting used by
 * Settings > Sensor units and the Racks screen.
 * @author Anvesh Rachakonda
 * @date 2026-11-28
 */
public class SensorUnitConverterUnitTest {

    private static final double DELTA = 0.0001;   // allowed difference for decimals

    // 1. TVOC: 450 ppb -> 0.45 ppm (coolant sensor removed, replaced by the water leak sensor)
    @Test
    public void convert_ppbToPpm() {
        assertEquals(0.45, SensorUnitConverter.convert(450, Unit.PPM_TVOC), DELTA);
    }

    // 2. eCO2: 612 ppm -> 0.0612 %
    @Test
    public void convert_ppmToPercent() {
        assertEquals(0.0612, SensorUnitConverter.convert(612, Unit.PERCENT), DELTA);
    }

    // 3. Current 3.2 A -> 3200 mA and power 1500 W -> 1.5 kW
    @Test
    public void convert_currentAndPower() {
        assertEquals(3200.0, SensorUnitConverter.convert(3.2, Unit.MILLIAMPERE), DELTA);
        assertEquals(1.5, SensorUnitConverter.convert(1500, Unit.KILOWATT), DELTA);
    }

    // 4. The base unit keeps the value; another unit changes it
    @Test
    public void convert_baseUnitKeepsValue() {
        assertEquals(612.0, SensorUnitConverter.convert(612, Unit.PPM), DELTA);
        assertNotEquals(612.0, SensorUnitConverter.convert(612, Unit.PERCENT), DELTA);
    }
    // 5. Rounding is half-up (12.345 -> 12.35, not 12.34)
    @Test
    public void round_halfUp() {
        assertEquals(12.35, SensorUnitConverter.round(12.345, 2), DELTA);
        assertEquals(12.0, SensorUnitConverter.round(11.5, 0), DELTA);
    }

    // 6. Decimal places are kept between 0 and 3
    @Test
    public void clampDecimals_keepsRange() {
        assertEquals(0, SensorUnitConverter.clampDecimals(-2));
        assertEquals(2, SensorUnitConverter.clampDecimals(2));
        assertEquals(3, SensorUnitConverter.clampDecimals(9));
    }

    // 7. A missing reading (NaN) is not changed by rounding and does not crash
    @Test
    public void round_notANumberIsSafe() {
        assertTrue(Double.isNaN(SensorUnitConverter.round(Double.NaN, 2)));
    }
    // 8. format() converts, rounds and adds the unit symbol
    @Test
    public void format_showsValueAndSymbol() {
        assertEquals("0.45 ppm", SensorUnitConverter.format(450, Unit.PPM_TVOC, 2, Locale.US));
        assertEquals("3200 mA", SensorUnitConverter.format(3.2, Unit.MILLIAMPERE, 0, Locale.US));
    }

    // 9. French phones use a comma instead of a dot
    @Test
    public void format_frenchUsesComma() {
        String text = SensorUnitConverter.format(1500, Unit.KILOWATT, 1, Locale.CANADA_FRENCH);
        assertEquals("1,5 kW", text);
        assertFalse(text.contains("."));
    }

    // 10. Too many decimal places are limited to 3
    @Test
    public void format_limitsDecimalsToThree() {
        assertEquals("2.500 kW", SensorUnitConverter.format(2500, Unit.KILOWATT, 9, Locale.US));
    }

    // 11. A saved unit name is read back; a wrong or missing one gives the default
    @Test
    public void unitFromName_validAndInvalid() {
        assertEquals(Unit.KILOWATT, SensorUnitConverter.unitFromName(Sensor.POWER, "KILOWATT"));
        assertEquals(Unit.WATT, SensorUnitConverter.unitFromName(Sensor.POWER, "CENTIMETRE"));
        assertEquals(Unit.WATT, SensorUnitConverter.unitFromName(Sensor.POWER, null));
    }

    // 12. Every sensor has at least 2 units and its default is the first (base) unit
    @Test
    public void unitsFor_everySensorHasUnits() {
        for (Sensor sensor : Sensor.values()) {
            List<Unit> units = SensorUnitConverter.unitsFor(sensor);
            assertNotNull(units);
            assertTrue(units.size() >= 2);
            assertEquals(units.get(0), SensorUnitConverter.defaultUnit(sensor));
        }
    }

    // 13. Units of one sensor never appear in another sensor's list
    @Test
    public void unitsFor_onlyMatchingSensor() {
        List<Unit> tvoc = SensorUnitConverter.unitsFor(Sensor.TVOC);
        assertTrue(tvoc.contains(Unit.PPM_TVOC));
        assertFalse(tvoc.contains(Unit.AMPERE));
    }
}
