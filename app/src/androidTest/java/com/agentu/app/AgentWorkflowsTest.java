package com.agentu.app;

import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.agentu.app.data.local.DemoSession;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.databinding.FragmentAgentListBinding;
import com.agentu.app.ui.jobs.JobsFragment;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AgentWorkflowsTest {
    private DemoSession session;

    @Before
    public void openDemoSession() {
        Context context = ApplicationProvider.getApplicationContext();
        session = new DemoSession(context);
        assertTrue(session.setActive(true));
    }

    @After
    public void clearDemoSession() {
        assertTrue(session.setActive(false));
    }

    @Test
    public void jobsSearchOpensDetailsAndPreservesQueryOnBack() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tab(scenario, R.id.tab_jobs);
            scenario.onActivity(activity -> text(activity, R.id.search).setText(" tEcHnOvA "));
            awaitRows(scenario, 1);
            openFirstResult(scenario);
            scenario.onActivity(activity -> {
                assertEquals("Android Developer Intern", text(activity, R.id.title).getText().toString());
                assertEquals(View.GONE, activity.findViewById(R.id.navigation).getVisibility());
                activity.getOnBackPressedDispatcher().onBackPressed();
            });
            idle();
            scenario.onActivity(activity -> {
                assertTrue(activity.getSupportFragmentManager().findFragmentById(R.id.destination) instanceof JobsFragment);
                assertEquals(" tEcHnOvA ", text(activity, R.id.search).getText().toString());
            });
        }
    }

    @Test
    public void assignmentFiltersCombineAndShowEmptyState() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tab(scenario, R.id.tab_assignments);
            awaitAssignmentRows(scenario, 4);
            choose(scenario, R.id.course, 1); // Mobile Application Development
            scenario.onActivity(activity -> {
                assertEquals("Mobile Application Development", text(activity, R.id.course).getText().toString());
                ViewGroup groups = activity.findViewById(R.id.assignmentGroups);
                assertEquals("Mobile Application Development",
                        ((TextView) groups.findViewById(R.id.rowCourse)).getText().toString());
                assertFalse(text(activity, R.id.course).getMaxLines() == 1);
                activity.<ChipGroup>findViewById(R.id.statusChips)
                        .findViewWithTag(DeadlineStatus.OVERDUE).performClick();
            });
            awaitAssignmentRows(scenario, 0);
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.assignmentEmpty).getVisibility());
                activity.<ChipGroup>findViewById(R.id.statusChips)
                        .findViewWithTag(DeadlineStatus.DUE_SOON).performClick();
            });
            awaitAssignmentRows(scenario, 1);
            scenario.onActivity(activity -> text(activity, R.id.assignmentSearch).setText("not a matching title"));
            awaitAssignmentRows(scenario, 0);
            click(scenario, R.id.assignmentClearFilters);
            awaitAssignmentRows(scenario, 4);
        }
    }

    @Test
    public void generationRejectsUnsupportedFilesAndOpensGeneratedNote() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tab(scenario, R.id.tab_notes);
            click(scenario, R.id.action);
            scenario.onActivity(activity -> assertFalse(activity.findViewById(R.id.generate).isEnabled()));
            choose(scenario, R.id.course, 0); // Mobile Application Development
            choose(scenario, R.id.material, 1); // ZIP file
            scenario.onActivity(activity -> assertFalse(activity.findViewById(R.id.generate).isEnabled()));
            choose(scenario, R.id.material, 0); // PDF file
            scenario.recreate();
            click(scenario, R.id.generate);
            awaitVisible(scenario, R.id.viewNotes);
            click(scenario, R.id.viewNotes);
            scenario.onActivity(activity -> assertEquals("Android Activity Lifecycle",
                    text(activity, R.id.title).getText().toString()));
        }
    }

    @Test
    public void notesFiltersOpenTheMatchingNote() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tab(scenario, R.id.tab_notes);
            choose(scenario, R.id.course, 3); // Database Systems
            scenario.onActivity(activity -> text(activity, R.id.search).setText("lecture_05"));
            awaitRows(scenario, 1);
            openFirstResult(scenario);
            scenario.onActivity(activity -> assertEquals("Database Normalization",
                    text(activity, R.id.title).getText().toString()));
        }
    }

    @Test
    public void validFormatWithUnreadableLectureShowsFailureAndAllowsRetry() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tab(scenario, R.id.tab_notes);
            click(scenario, R.id.action);
            choose(scenario, R.id.course, 3); // Computer Networks
            choose(scenario, R.id.material, 1); // Locked PDF
            click(scenario, R.id.generate);
            for (int i = 0; i < 80; i++) {
                boolean[] enabled = {false};
                scenario.onActivity(activity -> enabled[0] = activity.findViewById(R.id.generate).isEnabled());
                if (enabled[0]) {
                    break;
                }
                SystemClock.sleep(50);
            }
            scenario.onActivity(activity -> {
                assertEquals(activity.getString(R.string.generation_failed),
                        text(activity, R.id.feedback).getText().toString());
                assertTrue(activity.findViewById(R.id.generate).isEnabled());
            });
        }
    }

    @Test
    public void shortWindowsLeaveRoomForResultsBelowScrollableFilters() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                FragmentAgentListBinding binding = FragmentAgentListBinding.inflate(activity.getLayoutInflater());
                binding.title.setText(R.string.assignments);
                binding.intro.setText(R.string.demo_assignments_summary);
                float density = activity.getResources().getDisplayMetrics().density;
                int width = Math.round(360 * density);
                int height = Math.round(220 * density);
                binding.getRoot().measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));

                assertTrue(binding.controls.getMeasuredHeight() <= height * 0.60f);
                assertTrue(binding.results.getMeasuredHeight() >= Math.round(60 * density));
            });
        }
    }

    private void openFirstResult(ActivityScenario<MainActivity> scenario) {
        scenario.onActivity(activity -> {
            RecyclerView list = activity.findViewById(R.id.results);
            assertTrue(list.getChildAt(0).performClick());
        });
        idle();
    }

    private void tab(ActivityScenario<MainActivity> scenario, int id) {
        click(scenario, id);
    }

    private void click(ActivityScenario<MainActivity> scenario, int id) {
        scenario.onActivity(activity -> {
            View view = activity.findViewById(id);
            assertTrue(view.isEnabled());
            assertTrue(view.performClick());
        });
        idle();
    }

    private void choose(ActivityScenario<MainActivity> scenario, int id, int index) {
        scenario.onActivity(activity -> {
            AutoCompleteTextView view = activity.findViewById(id);
            view.getOnItemClickListener().onItemClick(null, null, index, index);
        });
        idle();
    }

    private void awaitAssignmentRows(ActivityScenario<MainActivity> scenario, int expected) {
        int[] count = {-1};
        for (int i = 0; i < 40 && count[0] != expected; i++) {
            idle();
            scenario.onActivity(activity -> {
                ViewGroup groups = activity.findViewById(R.id.assignmentGroups);
                count[0] = 0;
                for (int child = 0; child < groups.getChildCount(); child++) {
                    if (groups.getChildAt(child) instanceof MaterialCardView) {
                        count[0]++;
                    }
                }
            });
            if (count[0] != expected) {
                SystemClock.sleep(50);
            }
        }
        assertEquals(expected, count[0]);
    }

    private void awaitRows(ActivityScenario<MainActivity> scenario, int expected) {
        int[] count = {-1};
        for (int i = 0; i < 30 && count[0] != expected; i++) {
            idle();
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.results);
                count[0] = list.getAdapter().getItemCount();
            });
            if (count[0] != expected) {
                SystemClock.sleep(50);
            }
        }
        assertEquals(expected, count[0]);
        idle();
    }

    private void awaitVisible(ActivityScenario<MainActivity> scenario, int id) {
        boolean[] visible = {false};
        for (int i = 0; i < 80 && !visible[0]; i++) {
            idle();
            scenario.onActivity(activity -> visible[0] = activity.findViewById(id).getVisibility() == View.VISIBLE);
            if (!visible[0]) {
                SystemClock.sleep(50);
            }
        }
        assertTrue(visible[0]);
    }

    private TextView text(MainActivity activity, int id) {
        return activity.findViewById(id);
    }

    private void idle() {
        getInstrumentation().waitForIdleSync();
    }
}
