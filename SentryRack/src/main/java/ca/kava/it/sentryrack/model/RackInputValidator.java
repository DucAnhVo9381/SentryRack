// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import java.util.regex.Pattern;

// Rules for the three fields on the Register Rack screen.
// Keep the limits in sync with android:maxLength in register_rack_fragment.xml.
public final class RackInputValidator {

    public static final int RACK_NAME_MAX = 30;
    public static final int FLOOR_MAX = 20;
    public static final int ROOM_MAX = 30;

    // Starts with a letter or number, then letters, numbers, spaces and a few symbols
    private static final Pattern RACK_NAME = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} ._#-]*$");
    private static final Pattern FLOOR_OR_ROOM = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} .-]*$");

    public enum Result { VALID, EMPTY, INVALID }

    private RackInputValidator() {
        // Only static helpers
    }

    // Trims the text and turns every run of spaces into one space ("R   01 " -> "R 01")
    public static String normalize(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    public static Result validateRackName(String value) {
        return check(value, RACK_NAME, RACK_NAME_MAX);
    }

    public static Result validateFloor(String value) {
        return check(value, FLOOR_OR_ROOM, FLOOR_MAX);
    }

    public static Result validateRoom(String value) {
        return check(value, FLOOR_OR_ROOM, ROOM_MAX);
    }

    private static Result check(String value, Pattern allowed, int maxLength) {
        String text = normalize(value);
        if (text.isEmpty()) {
            return Result.EMPTY;
        }
        if (text.length() > maxLength || !allowed.matcher(text).matches()) {
            return Result.INVALID;
        }
        return Result.VALID;
    }
}
