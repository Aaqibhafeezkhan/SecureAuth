package com.example.authenticatorapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DeleteAccountConfirmationTest {
    private static final String SECRET = "JBSWY3DPEHPK3PXP";
    private final Context context =
            InstrumentationRegistry.getInstrumentation().getTargetContext();
    private ActivityScenario<MainActivity> scenario;

    @Before
    public void setUp() throws Exception {
        SecureStorage.save(context, "ui-test", SECRET);
        scenario = ActivityScenario.launch(MainActivity.class);
    }

    @After
    public void cleanUp() throws Exception {
        scenario.close();
        SecureStorage.clear(context);
    }

    @Test
    public void cancelKeepsAccount() throws Exception {
        onView(withId(R.id.deleteButton)).perform(scrollTo(), click());
        onView(withId(android.R.id.button2)).perform(click()); // Cancel

        assertEquals(SECRET, SecureStorage.loadSecret(context));
        assertEquals("ui-test", SecureStorage.loadAccount(context));
        onView(withId(R.id.accountLabel)).check(matches(withText("ui-test")));
        scenario.onActivity(activity -> {
            TextView code = activity.findViewById(R.id.codeView);
            assertTrue(code.getText().toString().matches("\\d{6}"));
        });
    }

    @Test
    public void confirmDeletesAccount() throws Exception {
        onView(withId(R.id.deleteButton)).perform(scrollTo(), click());
        onView(withId(android.R.id.button1)).perform(click()); // Delete

        assertNull(SecureStorage.loadSecret(context));
        onView(withId(R.id.accountLabel))
                .check(matches(withText("No account configured")));
        onView(withId(R.id.codeView)).check(matches(withText("------")));
    }
}
