package com.agentu.app;

import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.agentu.app.data.local.DemoSession;
import com.agentu.app.ui.assignments.AssignmentsFragment;
import com.agentu.app.ui.home.HomeFragment;
import com.agentu.app.ui.jobs.JobsFragment;
import com.agentu.app.ui.notes.NotesFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class FoundationNavigationTest {
    private DemoSession session;

    @Before
    public void createSession() {
        Context context = ApplicationProvider.getApplicationContext();
        session = new DemoSession(context);
        assertTrue(session.setActive(true));
    }

    @After
    public void clearSession() {
        assertTrue(session.setActive(false));
    }

    @Test
    public void selectedTabSurvivesRecreationAndBackReturnsHome() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            select(scenario, R.id.tab_jobs);
            checkDestination(scenario, R.id.tab_jobs, JobsFragment.class);
            select(scenario, R.id.tab_assignments);
            scenario.recreate();
            checkDestination(scenario, R.id.tab_assignments, AssignmentsFragment.class);
            select(scenario, R.id.tab_notes);
            checkDestination(scenario, R.id.tab_notes, NotesFragment.class);
            scenario.onActivity(activity -> activity.getOnBackPressedDispatcher().onBackPressed());
            checkDestination(scenario, R.id.tab_home, HomeFragment.class);
        }
    }

    @Test
    public void refreshUpdatesTheLocalSyncLabel() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            checkDestination(scenario, R.id.tab_home, HomeFragment.class);
            awaitLabel(scenario, R.id.jobsCount, "3");
            awaitLaidOut(scenario, R.id.jobsCount);
            awaitLaidOut(scenario, R.id.assignmentsCount);
            awaitLaidOut(scenario, R.id.notesCount);
            scenario.onActivity(activity -> {
                TextView jobs = activity.findViewById(R.id.jobsCount);
                assertEquals("3", jobs.getText().toString());
                assertTrue(jobs.getHeight() > 0);
                assertTrue(activity.findViewById(R.id.assignmentsCount).getHeight() > 0);
                assertTrue(activity.findViewById(R.id.notesCount).getHeight() > 0);
                assertTrue(activity.findViewById(R.id.refresh).performClick());
            });
            awaitLabel(scenario, R.id.lastSync, "Last refreshed");
        }
    }

    private void awaitLabel(ActivityScenario<MainActivity> scenario, int id, String prefix) {
        for (int attempt = 0; attempt < 80; attempt++) {
            boolean[] ready = {false};
            scenario.onActivity(activity -> {
                TextView label = activity.findViewById(id);
                ready[0] = label != null && label.getText().toString().startsWith(prefix);
            });
            if (ready[0]) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Expected label starting with " + prefix);
    }

    /** The first frame can arrive after the data observer sets the label text. */
    private void awaitLaidOut(ActivityScenario<MainActivity> scenario, int id) {
        for (int attempt = 0; attempt < 80; attempt++) {
            boolean[] ready = {false};
            scenario.onActivity(activity -> {
                android.view.View view = activity.findViewById(id);
                ready[0] = view != null && view.getHeight() > 0;
            });
            if (ready[0]) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Expected a laid-out view for " + id);
    }

    private void select(ActivityScenario<MainActivity> scenario, int tab) {
        scenario.onActivity(activity -> assertTrue(activity.findViewById(tab).performClick()));
    }

    private void checkDestination(ActivityScenario<MainActivity> scenario, int tab, Class<?> fragment) {
        getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> {
            BottomNavigationView navigation = activity.findViewById(R.id.navigation);
            assertEquals(tab, navigation.getSelectedItemId());
            assertTrue(fragment.isInstance(activity.getSupportFragmentManager().findFragmentById(R.id.destination)));
        });
    }
}
