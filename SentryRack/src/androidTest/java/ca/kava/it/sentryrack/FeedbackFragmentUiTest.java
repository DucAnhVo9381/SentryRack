// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import android.content.Context;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import ca.kava.it.sentryrack.view.FeedbackFragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

/**
 * Espresso UI tests for the Customer Feedback screen (Deliverable 5 #18 d, e).
 * Only the Feedback screen is opened (no login needed) and no valid form is
 * submitted, so the tests never write to Firebase.
 * @author Anvesh Rachakonda
 * @date 2026-11-29
 */
@RunWith(AndroidJUnit4.class)
public class FeedbackFragmentUiTest {

    private FragmentScenario<FeedbackFragment> scenario;

    @Before
    public void setUp() {
        // Clear the saved 24-hour limit on the emulator so Submit is always enabled
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("feedback_prefs", Context.MODE_PRIVATE)
                .edit().clear().commit();

        scenario = FragmentScenario.launchInContainer(
                FeedbackFragment.class, null, R.style.Theme_SentryRack);
    }

    @After
    public void tearDown() {
        scenario.close();
    }

    // 1. The form opens with Submit enabled and the "Tap a star" hint
    @Test
    public void form_isShownWithSubmitEnabled() {
        onView(withId(R.id.fbNameInput)).check(matches(isDisplayed()));
        onView(withId(R.id.fbSubmitButton)).check(matches(isEnabled()));
        onView(withId(R.id.fbRatingText)).check(matches(withText(R.string.fb_rating_tap)));
    }
}