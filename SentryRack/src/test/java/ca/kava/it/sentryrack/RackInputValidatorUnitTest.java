// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import ca.kava.it.sentryrack.model.RackInputValidator;
import ca.kava.it.sentryrack.model.RackInputValidator.Result;

import static org.junit.Assert.assertEquals;

/**
 * JUnit tests for RackInputValidator.
 * Checks the rules of the Rack Name, Floor and Room fields on the Register Rack screen.
 */
public class RackInputValidatorUnitTest {

    private static String repeat(char c, int times) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < times; i++) {
            text.append(c);
        }
        return text.toString();
    }

    // 1. Extra spaces are removed
    @Test
    public void normalize_trimsAndCollapsesSpaces() {
        assertEquals("R 01", RackInputValidator.normalize("  R   01 "));
    }

    // 2. Null becomes an empty text
    @Test
    public void normalize_null_returnsEmptyText() {
        assertEquals("", RackInputValidator.normalize(null));
    }

    // 3. Normal rack names are accepted
    @Test
    public void validateRackName_realNames_areValid() {
        assertEquals(Result.VALID, RackInputValidator.validateRackName("R-001"));
        assertEquals(Result.VALID, RackInputValidator.validateRackName("Rack_01"));
        assertEquals(Result.VALID, RackInputValidator.validateRackName("A1"));
        assertEquals(Result.VALID, RackInputValidator.validateRackName("Rack #5"));
        assertEquals(Result.VALID, RackInputValidator.validateRackName("Baie É1"));
    }

    // 4. Empty, blank and null rack names are reported as empty
    @Test
    public void validateRackName_emptyBlankOrNull_isEmpty() {
        assertEquals(Result.EMPTY, RackInputValidator.validateRackName(""));
        assertEquals(Result.EMPTY, RackInputValidator.validateRackName("   "));
        assertEquals(Result.EMPTY, RackInputValidator.validateRackName(null));
    }

    // 5. Rack names with forbidden characters are refused
    @Test
    public void validateRackName_forbiddenCharacters_isInvalid() {
        assertEquals(Result.INVALID, RackInputValidator.validateRackName("R@01"));
        assertEquals(Result.INVALID, RackInputValidator.validateRackName("<script>"));
        assertEquals(Result.INVALID, RackInputValidator.validateRackName("-R1"));
        assertEquals(Result.INVALID, RackInputValidator.validateRackName("R/01"));
    }

    // 6. The rack name limit is 30 characters
    @Test
    public void validateRackName_lengthLimit_is30() {
        assertEquals(Result.VALID, RackInputValidator.validateRackName(repeat('R', 30)));
        assertEquals(Result.INVALID, RackInputValidator.validateRackName(repeat('R', 31)));
    }

    // 7. Normal floors are accepted
    @Test
    public void validateFloor_realFloors_areValid() {
        assertEquals(Result.VALID, RackInputValidator.validateFloor("Floor 1"));
        assertEquals(Result.VALID, RackInputValidator.validateFloor("B2"));
        assertEquals(Result.VALID, RackInputValidator.validateFloor("Ground"));
        assertEquals(Result.VALID, RackInputValidator.validateFloor("1st"));
    }

    // 8. Floors that are empty, have forbidden characters or are too long are refused
    @Test
    public void validateFloor_badInput_isEmptyOrInvalid() {
        assertEquals(Result.EMPTY, RackInputValidator.validateFloor(" "));
        assertEquals(Result.INVALID, RackInputValidator.validateFloor("Floor/1"));
        assertEquals(Result.INVALID, RackInputValidator.validateFloor("#1"));
        assertEquals(Result.VALID, RackInputValidator.validateFloor(repeat('F', 20)));
        assertEquals(Result.INVALID, RackInputValidator.validateFloor(repeat('F', 21)));
    }

    // 9. Normal rooms are accepted
    @Test
    public void validateRoom_realRooms_areValid() {
        assertEquals(Result.VALID, RackInputValidator.validateRoom("Room A"));
        assertEquals(Result.VALID, RackInputValidator.validateRoom("A-12"));
        assertEquals(Result.VALID, RackInputValidator.validateRoom("Server Room 2.1"));
    }

    // 10. Rooms that are empty, have forbidden characters or are too long are refused
    @Test
    public void validateRoom_badInput_isEmptyOrInvalid() {
        assertEquals(Result.EMPTY, RackInputValidator.validateRoom(""));
        assertEquals(Result.INVALID, RackInputValidator.validateRoom("Room_A"));
        assertEquals(Result.VALID, RackInputValidator.validateRoom(repeat('A', 30)));
        assertEquals(Result.INVALID, RackInputValidator.validateRoom(repeat('A', 31)));
    }

    // 11. Spaces around and inside the text do not make a valid name invalid
    @Test
    public void validate_extraSpaces_areIgnored() {
        assertEquals(Result.VALID, RackInputValidator.validateRackName("  R-001  "));
        assertEquals(Result.VALID, RackInputValidator.validateRackName("R    01"));
        assertEquals(Result.VALID, RackInputValidator.validateFloor("  Floor   1 "));
    }
}
