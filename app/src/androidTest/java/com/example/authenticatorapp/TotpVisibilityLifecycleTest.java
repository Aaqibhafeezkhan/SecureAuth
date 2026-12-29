package com.example.authenticatorapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TotpVisibilityLifecycleTest {
    private static final String SECRET = "JBSWY3DPEHPK3PXP";
    private final Context context =
            InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Before
    public void setUp() throws Exception {
        SecureStorage.save(context, "lifecycle-test", SECRET);
    }

    @After
    public void cleanUp() throws Exception {
        SecureStorage.clear(context);
    }

    @Test
    public void stopHidesCodeAndStartRestoresIt() throws Exception {
        try (ActivityScenario<MainActivity> scenario =
                     ActivityScenario.launch(MainActivity.class)) {
            assertCodeVisible(scenario);

            scenario.moveToState(Lifecycle.State.CREATED); // calls onStop
            scenario.onActivity(activity -> {
                assertEquals("------", text(activity, R.id.codeView));
                assertEquals("Code hidden", text(activity, R.id.timerView));
            });
            assertEquals(SECRET, SecureStorage.loadSecret(context));
            assertEquals("lifecycle-test", SecureStorage.loadAccount(context));

            scenario.moveToState(Lifecycle.State.RESUMED); // calls onStart
            assertCodeVisible(scenario);
        }
    }

    private static void assertCodeVisible(ActivityScenario<MainActivity> scenario) {
        scenario.onActivity(activity -> {
            assertTrue(text(activity, R.id.codeView).matches("\\d{6}"));
            assertTrue(text(activity, R.id.timerView)
                    .matches("Refreshes in ([1-9]|[12]\\d|30)s"));
        });
    }

    private static String text(MainActivity activity, int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }
}
