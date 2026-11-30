// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.RatingBar;

import androidx.annotation.StringRes;
import androidx.fragment.app.testing.FragmentScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.textfield.TextInputLayout;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Locale;

import ca.kava.it.sentryrack.view.FeedbackFragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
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

    // 2. Submitting an empty form shows an error under every field
    @Test
    public void emptyForm_showsAllErrors() {
        fillForm("", "", "", "");
        onView(withId(R.id.fbSubmitButton)).perform(pressButton());

        onView(withId(R.id.fbNameLayout)).check(matches(hasError(R.string.feedback_name_error)));
        onView(withId(R.id.fbPhoneLayout)).check(matches(hasError(R.string.feedback_phone_error)));
        onView(withId(R.id.fbEmailLayout)).check(matches(hasError(R.string.feedback_email_error)));
        onView(withId(R.id.fbCommentLayout)).check(matches(hasError(R.string.feedback_empty_error)));
        onView(withId(R.id.fbRatingText)).check(matches(withText(R.string.feedback_rating_error)));
    }

    // 3. Invalid email "aaa@" is refused
    @Test
    public void invalidEmail_showsEmailError() {
        fillForm("", "", "aaa@", "");
        onView(withId(R.id.fbSubmitButton)).perform(pressButton());

        onView(withId(R.id.fbEmailLayout)).check(matches(hasError(R.string.feedback_email_error)));
    }
    // 4. Valid email "aaa@bbb.com" is accepted (name is empty, so nothing is sent)
    @Test
    public void validEmail_hasNoEmailError() {
        fillForm("", "", "aaa@bbb.com", "");
        onView(withId(R.id.fbSubmitButton)).perform(pressButton());

        onView(withId(R.id.fbEmailLayout)).check(matches(hasNoError()));
        onView(withId(R.id.fbNameLayout)).check(matches(hasError(R.string.feedback_name_error)));
    }

    // 5. Phone must have exactly 10 digits: 9 digits is refused, 10 digits is accepted
    @Test
    public void phone_mustHaveTenDigits() {
        fillForm("", "416555123", "", "");
        onView(withId(R.id.fbSubmitButton)).perform(pressButton());
        onView(withId(R.id.fbPhoneLayout)).check(matches(hasError(R.string.feedback_phone_error)));

        fillForm("", "4165551234", "", "");
        onView(withId(R.id.fbSubmitButton)).perform(pressButton());
        onView(withId(R.id.fbPhoneLayout)).check(matches(hasNoError()));
    }
    // 6. Half stars round up to the next label: 3.5 -> "Great · 3.5 / 5", 5 -> "Excellent! · 5 / 5"
    @Test
    public void rating_showsLabelForHalfAndFullStars() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

        onView(withId(R.id.fbRatingBar)).perform(setRating(3.5f));
        String halfStars = context.getString(R.string.fb_rating_value,
                context.getString(R.string.fb_rating_4),
                String.format(Locale.getDefault(), "%.1f", 3.5f));
        onView(withId(R.id.fbRatingText)).check(matches(withText(halfStars)));

        onView(withId(R.id.fbRatingBar)).perform(setRating(5f));
        String fullStars = context.getString(R.string.fb_rating_value,
                context.getString(R.string.fb_rating_5), "5");
        onView(withId(R.id.fbRatingText)).check(matches(withText(fullStars)));
    }

    //--- HELPERS ---

    // Sets all 4 text fields (clears anything filled in from the signed-in account)
    private void fillForm(String name, String phone, String email, String comment) {
        onView(withId(R.id.fbNameInput)).perform(setText(name));
        onView(withId(R.id.fbPhoneInput)).perform(setText(phone));
        onView(withId(R.id.fbEmailInput)).perform(setText(email));
        onView(withId(R.id.fbCommentInput)).perform(setText(comment));
    }

    // Puts text in a field, even if it is scrolled below the screen
    private static ViewAction setText(final String text) {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(EditText.class);
            }

            @Override
            public String getDescription() {
                return "set text \"" + text + "\"";
            }

            @Override
            public void perform(UiController uiController, View view) {
                ((EditText) view).setText(text);
                uiController.loopMainThreadUntilIdle();
            }
        };
    }

    // Presses Submit, even if it is scrolled below the screen
    private static ViewAction pressButton() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isEnabled();
            }

            @Override
            public String getDescription() {
                return "press button";
            }

            @Override
            public void perform(UiController uiController, View view) {
                view.performClick();
                uiController.loopMainThreadUntilIdle();
            }
        };
    }
    // Sets the star rating, like a user tapping the stars
    private static ViewAction setRating(final float stars) {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(RatingBar.class);
            }

            @Override
            public String getDescription() {
                return "set rating " + stars;
            }

            @Override
            public void perform(UiController uiController, View view) {
                ((RatingBar) view).setRating(stars);
                uiController.loopMainThreadUntilIdle();
            }
        };
    }

    // Checks that a TextInputLayout shows exactly this error message
    private static Matcher<View> hasError(@StringRes final int errorResId) {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("has error text from resource " + errorResId);
            }

            @Override
            protected boolean matchesSafely(TextInputLayout layout) {
                CharSequence error = layout.getError();
                return error != null
                        && layout.getContext().getString(errorResId).contentEquals(error);
            }
        };
    }
    // Checks that a TextInputLayout shows no error
    private static Matcher<View> hasNoError() {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("has no error");
            }

            @Override
            protected boolean matchesSafely(TextInputLayout layout) {
                return layout.getError() == null || layout.getError().length() == 0;
            }
        };
    }
}