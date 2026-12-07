// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

/**
 * Normal range of each measured sensor, used by the status chips on the Rack details screen.
 * A reading is compared with its range:
 *   below LOW            -> DECREASED  (less activity than normal)
 *   LOW .. below HIGH    -> NORMAL
 *   HIGH .. below LIMIT  -> INCREASED  (more activity than normal, warning)
 *   LIMIT and above      -> VERY_HIGH  (critical)
 * HIGH and LIMIT are the same thresholds rackMonitor.py uses for its warnings and alerts,
 * so the chips always agree with the alerts. Keep both files in sync.
 * Door and water sensors have no range: they are only open/closed and normal/leak.
 * Plain Java, so it is tested with JUnit (SensorNormUnitTest).
 * @author Anvesh Rachakonda
 * @date 2026-12-07
 */
public final class SensorNorm {

    public enum Level { DECREASED, NORMAL, INCREASED, VERY_HIGH }

    /** Values in the base unit Firebase stores (A, W, index 1-5, ppb, ppm). */
    public enum Sensor {
        CURRENT(1.0, 8.0, 10.0),      // amperes: HIGH_CURRENT 8, OVER_CURRENT 10
        POWER(120, 960, 1200),        // watts at 120 V: same limits as the current
        AQI(0, 3, 4),                 // index 1-5: ELEVATED_AIR 3, POOR_AIR 4 (no "too low")
        TVOC(0, 250, 400),            // ppb: ELEVATED_AIR 250, POOR_AIR 400 (no "too low")
        ECO2(400, 1000, 1500);        // ppm: outdoor air is about 400

        public final double low;
        public final double high;
        public final double limit;

        Sensor(double low, double high, double limit) {
            this.low = low;
            this.high = high;
            this.limit = limit;
        }
    }

    private SensorNorm() {
        // Only static helpers
    }

    /** Where a reading sits compared with the normal range of its sensor. */
    public static Level levelOf(Sensor sensor, double value) {
        if (sensor == null || Double.isNaN(value)) return Level.NORMAL;   // no reading: nothing to flag
        if (value >= sensor.limit) return Level.VERY_HIGH;
        if (value >= sensor.high) return Level.INCREASED;
        if (value < sensor.low) return Level.DECREASED;
        return Level.NORMAL;
    }
}
