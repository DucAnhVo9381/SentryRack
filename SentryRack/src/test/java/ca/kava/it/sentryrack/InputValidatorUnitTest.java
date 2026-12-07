// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import org.junit.Test;

import ca.kava.it.sentryrack.model.InputValidator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for InputValidator (Deliverable 5 #18 a, e).
 * Checks valid and invalid input used by the Login, Sign up and Register Rack screens.
 * @author Anvesh Rachakonda
 * @date 2026-11-26
 */
public class InputValidatorUnitTest {

    // 1. The test account email is accepted
    @Test
    public void isValidEmail_validEmail_returnsTrue() {
        assertTrue(InputValidator.isValidEmail("aaa@bbb.com"));
    }

    // 2. Email with nothing after @ is refused
    @Test
    public void isValidEmail_missingDomain_returnsFalse() {
        assertFalse(InputValidator.isValidEmail("aaa@"));
    }

    // 3. Email without a dot in the domain, without @, or null is refused
    @Test
    public void isValidEmail_otherInvalidEmails_returnFalse() {
        assertFalse(InputValidator.isValidEmail("aaa@bbb"));
        assertFalse(InputValidator.isValidEmail("aaabbb.com"));
        assertFalse(InputValidator.isValidEmail(null));
    }

    // 4. A valid and an invalid email never give the same answer
    @Test
    public void isValidEmail_validAndInvalid_giveDifferentResults() {
        assertNotEquals(InputValidator.isValidEmail("aaa@bbb.com"),
                InputValidator.isValidEmail("aaa@"));
    }


    // 5. The test account password follows all the rules
    @Test
    public void isValidPassword_strongPassword_returnsTrue() {
        assertTrue(InputValidator.isValidPassword("Admin101!"));
    }

    // 6. Passwords missing one rule are refused
    @Test
    public void isValidPassword_weakPasswords_returnFalse() {
        assertFalse(InputValidator.isValidPassword("admin101!"));   // no upper case
        assertFalse(InputValidator.isValidPassword("ADMIN101!"));   // no lower case
        assertFalse(InputValidator.isValidPassword("Adminabc!"));   // no digit
        assertFalse(InputValidator.isValidPassword("Admin1010"));   // no special character
        assertFalse(InputValidator.isValidPassword("Adm101!"));     // shorter than 9
    }

    // 7. Spaces are not allowed inside a password
    @Test
    public void isValidPassword_withSpace_returnsFalse() {
        assertFalse(InputValidator.isValidPassword("Admin 101!"));
    }

    // 8. Confirm password must be exactly the same
    @Test
    public void passwordsMatch_sameAndDifferent() {
        assertTrue(InputValidator.passwordsMatch("Admin101!", "Admin101!"));
        assertFalse(InputValidator.passwordsMatch("Admin101!", "admin101!"));
        assertFalse(InputValidator.passwordsMatch(null, "Admin101!"));
    }

    // 9. Full names with spaces, apostrophes and hyphens are accepted
    @Test
    public void isValidFullName_realNames_returnTrue() {
        assertTrue(InputValidator.isValidFullName("Anvesh Rachakonda"));
        assertTrue(InputValidator.isValidFullName("Mary-Jane O'Neil"));
    }

    // 10. Names with digits or symbols are refused
    @Test
    public void isValidFullName_invalidNames_returnFalse() {
        assertFalse(InputValidator.isValidFullName("John3"));
        assertFalse(InputValidator.isValidFullName("@nvesh"));
        assertFalse(InputValidator.isValidFullName(""));
    }

    // 11. Canadian phone numbers in common formats are accepted, wrong ones refused
    @Test
    public void isValidPhoneNumber_validAndInvalid() {
        assertTrue(InputValidator.isValidPhoneNumber("4165551234"));
        assertTrue(InputValidator.isValidPhoneNumber("(416) 555-1234"));
        assertTrue(InputValidator.isValidPhoneNumber("+1 416 555 1234"));
        assertFalse(InputValidator.isValidPhoneNumber("1165551234"));   // area code cannot start with 1
        assertFalse(InputValidator.isValidPhoneNumber("41655512"));     // too short
    }

    // 12. Blank check: empty, spaces only and null are blank; text is not
    @Test
    public void isBlank_detectsEmptyInput() {
        assertTrue(InputValidator.isBlank(""));
        assertTrue(InputValidator.isBlank("   "));
        assertTrue(InputValidator.isBlank(null));
        assertEquals(false, InputValidator.isBlank("aaa@bbb.com"));
    }

    // 13. All regex patterns are created when the class loads
    @Test
    public void patterns_areCreated() {
        assertNotNull(InputValidator.EMAIL_PATTERN);
        assertNotNull(InputValidator.PASSWORD_PATTERN);
        assertNotNull(InputValidator.PHONE_PATTERN);
        assertNotNull(InputValidator.FULL_NAME);
        assertNotNull(InputValidator.RACK_NAME_PATTERN);
        assertNotNull(InputValidator.FLOOR_ROOM_PATTERN);
    }

    private static String repeat(char c, int times) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < times; i++) {
            text.append(c);
        }
        return text.toString();
    }

    // 14. Extra spaces are removed
    @Test
    public void normalizeSpaces_trimsAndCollapsesSpaces() {
        assertEquals("R 01", InputValidator.normalizeSpaces("  R   01 "));
    }

    // 15. Null becomes an empty text
    @Test
    public void normalizeSpaces_null_returnsEmptyText() {
        assertEquals("", InputValidator.normalizeSpaces(null));
    }

    // 16. Normal rack names are accepted
    @Test
    public void isValidRackName_realNames_returnTrue() {
        assertTrue(InputValidator.isValidRackName("R-001"));
        assertTrue(InputValidator.isValidRackName("Rack_01"));
        assertTrue(InputValidator.isValidRackName("A1"));
        assertTrue(InputValidator.isValidRackName("Rack #5"));
        assertTrue(InputValidator.isValidRackName("Baie É1"));
    }

    // 17. Empty rack names and rack names with forbidden characters are refused
    @Test
    public void isValidRackName_emptyOrForbiddenCharacters_returnFalse() {
        assertFalse(InputValidator.isValidRackName(""));
        assertFalse(InputValidator.isValidRackName("   "));
        assertFalse(InputValidator.isValidRackName(null));
        assertFalse(InputValidator.isValidRackName("R@01"));
        assertFalse(InputValidator.isValidRackName("<script>"));
        assertFalse(InputValidator.isValidRackName("-R1"));
        assertFalse(InputValidator.isValidRackName("R/01"));
    }

    // 18. The rack name limit is 30 characters
    @Test
    public void isValidRackName_lengthLimit_is30() {
        assertTrue(InputValidator.isValidRackName(repeat('R', 30)));
        assertFalse(InputValidator.isValidRackName(repeat('R', 31)));
    }

    // 19. Normal floors are accepted
    @Test
    public void isValidFloorName_realFloors_returnTrue() {
        assertTrue(InputValidator.isValidFloorName("Floor 1"));
        assertTrue(InputValidator.isValidFloorName("B2"));
        assertTrue(InputValidator.isValidFloorName("Ground"));
        assertTrue(InputValidator.isValidFloorName("1st"));
    }

    // 20. Floors that are empty, have forbidden characters or are too long are refused
    @Test
    public void isValidFloorName_badInput_returnsFalse() {
        assertFalse(InputValidator.isValidFloorName(" "));
        assertFalse(InputValidator.isValidFloorName("Floor/1"));
        assertFalse(InputValidator.isValidFloorName("#1"));
        assertTrue(InputValidator.isValidFloorName(repeat('F', 20)));
        assertFalse(InputValidator.isValidFloorName(repeat('F', 21)));
    }

    // 21. Normal rooms are accepted
    @Test
    public void isValidRoomName_realRooms_returnTrue() {
        assertTrue(InputValidator.isValidRoomName("Room A"));
        assertTrue(InputValidator.isValidRoomName("A-12"));
        assertTrue(InputValidator.isValidRoomName("Server Room 2.1"));
    }

    // 22. Rooms that are empty, have forbidden characters or are too long are refused
    @Test
    public void isValidRoomName_badInput_returnsFalse() {
        assertFalse(InputValidator.isValidRoomName(""));
        assertFalse(InputValidator.isValidRoomName("Room_A"));
        assertTrue(InputValidator.isValidRoomName(repeat('A', 30)));
        assertFalse(InputValidator.isValidRoomName(repeat('A', 31)));
    }

    // 23. Spaces around and inside the text do not make a valid name invalid
    @Test
    public void rackFieldValidators_extraSpaces_areIgnored() {
        assertTrue(InputValidator.isValidRackName("  R-001  "));
        assertTrue(InputValidator.isValidRackName("R    01"));
        assertTrue(InputValidator.isValidFloorName("  Floor   1 "));
    }
}
