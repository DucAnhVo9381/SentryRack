// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import org.junit.Test;

import ca.kava.it.sentryrack.view.SensorUnitConverter;
import ca.kava.it.sentryrack.view.SensorUnitConverter.Unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for SensorUnitConverter (Deliverable 5 #18 a, b).
 * Checks the unit conversion, rounding and formatting used by
 * Settings > Sensor units and the Racks screen.
 * @author Anvesh Rachakonda
 * @date 2026-11-28
 */
public class SensorUnitConverterUnitTest {

    private static final double DELTA = 0.0001;   // allowed difference for decimals

    // 1. Coolant: 124.5 mm -> 12.45 cm
    @Test
    public void convert_millimetresToCentimetres() {
        assertEquals(12.45, SensorUnitConverter.convert(124.5, Unit.CENTIMETRE), DELTA);
    }

    // 2. Coolant: 25.4 mm -> exactly 1 inch
    @Test
    public void convert_millimetresToInches() {
        assertEquals(1.0, SensorUnitConverter.convert(25.4, Unit.INCH), DELTA);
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
}
