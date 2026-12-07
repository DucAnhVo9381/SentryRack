// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import ca.kava.it.sentryrack.model.SensorNorm;
import ca.kava.it.sentryrack.model.SensorNorm.Level;
import ca.kava.it.sentryrack.model.SensorNorm.Sensor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for SensorNorm: the Normal / Increased / Decreased chips on Rack details.
 * @author Anvesh Rachakonda
 * @date 2026-12-07
 */
public class SensorNormUnitTest {

    // 1. A normal current (4 A) is NORMAL
    @Test
    public void current_inRange_isNormal() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.CURRENT, 4.0));
    }

    // 2. 8 A is the warning threshold of rackMonitor.py: INCREASED
    @Test
    public void current_atWarningThreshold_isIncreased() {
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.CURRENT, 8.0));
    }

    // 3. 10 A and more is over-current: VERY_HIGH
    @Test
    public void current_atLimit_isVeryHigh() {
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.CURRENT, 10.0));
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.CURRENT, 11.5));
    }

    // 4. Almost no current (0.5 A) means less activity than normal
    @Test
    public void current_belowLow_isDecreased() {
        assertEquals(Level.DECREASED, SensorNorm.levelOf(Sensor.CURRENT, 0.5));
    }

    // 5. Power uses the same limits as current at 120 V
    @Test
    public void power_followsCurrentLimits() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.POWER, 480));
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.POWER, 1000));
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.POWER, 1200));
    }

    // 6. AQI: 1-2 normal, 3 increased, 4-5 very high; never "decreased"
    @Test
    public void aqi_levels() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.AQI, 1));
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.AQI, 3));
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.AQI, 5));
        assertNotEquals(Level.DECREASED, SensorNorm.levelOf(Sensor.AQI, 1));
    }

    // 7. TVOC: clean air (20 ppb) is normal, 250 increased, 400 very high
    @Test
    public void tvoc_levels() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.TVOC, 20));
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.TVOC, 250));
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.TVOC, 400));
    }

    // 8. eCO2: 450 ppm normal, 1200 increased, 1800 very high, 350 decreased
    @Test
    public void eco2_levels() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.ECO2, 450));
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.ECO2, 1200));
        assertEquals(Level.VERY_HIGH, SensorNorm.levelOf(Sensor.ECO2, 1800));
        assertEquals(Level.DECREASED, SensorNorm.levelOf(Sensor.ECO2, 350));
    }

    // 9. A missing reading (NaN) or no sensor is never flagged
    @Test
    public void missingReading_isNormal() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.TVOC, Double.NaN));
        assertEquals(Level.NORMAL, SensorNorm.levelOf(null, 5));
    }

    // 10. Every sensor has a range in the right order: low <= high < limit
    @Test
    public void everySensor_hasOrderedRange() {
        for (Sensor sensor : Sensor.values()) {
            assertNotNull(sensor);
            assertTrue(sensor.low <= sensor.high);
            assertTrue(sensor.high < sensor.limit);
        }
    }

    // 11. Just below a threshold is still the lower level
    @Test
    public void justBelowThreshold_staysLower() {
        assertEquals(Level.NORMAL, SensorNorm.levelOf(Sensor.CURRENT, 7.99));
        assertEquals(Level.INCREASED, SensorNorm.levelOf(Sensor.CURRENT, 9.99));
        assertFalse(SensorNorm.levelOf(Sensor.CURRENT, 1.0) == Level.DECREASED);
    }
}
