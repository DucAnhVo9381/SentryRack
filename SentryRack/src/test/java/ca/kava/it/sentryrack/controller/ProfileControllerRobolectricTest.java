// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.controller;

import android.graphics.Bitmap;
import android.graphics.Color;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotEquals;

/**
 * Robolectric tests for ProfileController (Deliverable 5 #18 c).
 * Robolectric runs real Android classes (Bitmap, Base64) on the computer,
 * so the Account photo code can be tested without a phone.
 * @author Anvesh Rachakonda
 * @date 2026-11-28
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProfileControllerRobolectricTest {

    // Plain coloured picture, like one picked from the gallery
    private static Bitmap picture(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.BLUE);
        return bitmap;
    }

    // 1. A picked photo becomes Base64 text that can be saved in Firebase
    @Test
    public void encodePhoto_returnsText() {
        String text = ProfileController.encodePhoto(picture(400, 300));
        assertNotNull(text);
        assertFalse(text.isEmpty());
    }

    // 2. Any photo is saved as a 256 x 256 square (centre crop)
    @Test
    public void encodeThenDecode_gives256Square() {
        Bitmap saved = ProfileController.decodePhoto(
                ProfileController.encodePhoto(picture(1200, 800)));
        assertNotNull(saved);
        assertEquals(256, saved.getWidth());
        assertEquals(256, saved.getHeight());
    }

    // 3. No photo saved yet (null or empty text) -> default picture is shown
    @Test
    public void decodePhoto_nullOrEmpty_returnsNull() {
        assertNull(ProfileController.decodePhoto(null));
        assertNull(ProfileController.decodePhoto(""));
    }

    // 4. Damaged text in Firebase does not crash the app -> default picture is shown
    @Test
    public void decodePhoto_damagedText_returnsNull() {
        assertNull(ProfileController.decodePhoto("%%%not-a-photo%%%"));
    }
    // 5. Account name: letters, spaces, dots, apostrophes and hyphens, 2-50 characters
    @Test
    public void isValidName_validAndInvalid() {
        assertTrue(ProfileController.isValidName("Anvesh Rachakonda"));
        assertTrue(ProfileController.isValidName("Mary-Jane O'Neil"));
        assertFalse(ProfileController.isValidName("A"));          // too short
        assertFalse(ProfileController.isValidName("Anvesh123"));  // digits
        assertFalse(ProfileController.isValidName(null));
    }

    // 6. New password: 9+ characters with upper, lower, digit and special character
    @Test
    public void isStrongPassword_validAndInvalid() {
        assertTrue(ProfileController.isStrongPassword("Admin101!"));
        assertFalse(ProfileController.isStrongPassword("admin101!"));  // no upper case
        assertFalse(ProfileController.isStrongPassword("Admin101"));   // no special character
        assertFalse(ProfileController.isStrongPassword("Adm1!"));      // too short
        assertFalse(ProfileController.isStrongPassword(null));
    }
    // 7. A saved role key gives its position in the role list; unknown keys give -1
    @Test
    public void roleIndex_knownAndUnknownRoles() {
        assertEquals(0, ProfileController.roleIndex("technician"));
        assertEquals(3, ProfileController.roleIndex("it_admin"));
        assertEquals(-1, ProfileController.roleIndex("manager"));
        assertEquals(-1, ProfileController.roleIndex(null));
    }

    // 8. Every role key has its own label, and no two roles share a position
    @Test
    public void roles_keysAndLabelsMatch() {
        assertEquals(ProfileController.ROLE_KEYS.length, ProfileController.ROLE_LABELS.length);
        assertNotEquals(ProfileController.roleIndex("technician"),
                ProfileController.roleIndex("network_engineer"));
    }
}