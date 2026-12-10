package com.agentu.app;

import android.app.NotificationManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.databinding.ActivityMainBinding;
import com.agentu.app.ui.assignments.AssignmentsFragment;
import com.agentu.app.ui.auth.LoginActivity;
import com.agentu.app.ui.home.HomeFragment;
import com.agentu.app.ui.jobs.JobsFragment;
import com.agentu.app.ui.notes.NotesFragment;
import com.agentu.app.notifications.DeviceRegistration;
import com.agentu.app.notifications.ReminderSettings;
import com.agentu.app.utils.SystemBars;
import com.agentu.app.utils.ConnectivityStatus;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.CacheState;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.viewmodel.SessionViewModel;

public final class MainActivity extends AppCompatActivity {
    private static final String SELECTED_TAB = "selected_tab";
    private ActivityMainBinding binding;
    private SessionViewModel session;
    private OnBackPressedCallback backToHome;
    private int selectedTab;
    private boolean openingDetail;
    private DashboardViewModel dashboard;
    private boolean offline;
    private ReminderSettings reminders;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        reminders = new ReminderSettings(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SystemBars.apply(getWindow(), binding.getRoot(), binding.navigation);
        dashboard = new ViewModelProvider(this).get(DashboardViewModel.class);
        if (savedInstanceState != null) {
            restoreFilters(savedInstanceState);
        }
        binding.cacheStatus.setOnClickListener(view -> dashboard.retryCache());
        dashboard.cacheState().observe(this, state -> {
            if (state == CacheState.SIGN_IN_REQUIRED) {
                session.signOut();
            } else {
                renderCacheStatus();
            }
        });
        new ConnectivityStatus(this).observe(this, connected -> {
            offline = !connected;
            renderCacheStatus();
        });

        backToHome = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                FragmentManager manager = getSupportFragmentManager();
                if (manager.getBackStackEntryCount() > 0) {
                    manager.popBackStack();
                } else {
                    openTab(R.id.tab_home);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backToHome);

        int restoredTab = savedInstanceState == null ? R.id.tab_home
                : savedInstanceState.getInt(SELECTED_TAB, R.id.tab_home);
        binding.navigation.setSelectedItemId(restoredTab);
        if (getSupportFragmentManager().getBackStackEntryCount() == 0) {
            showTab(restoredTab);
        } else {
            selectedTab = restoredTab;
        }
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            openingDetail = false;
            updateNavigation();
        });
        updateNavigation();
        binding.navigation.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });

        session = new ViewModelProvider(this).get(SessionViewModel.class);
        session.state().observe(this, state -> {
            if (state == SessionViewModel.State.SIGNED_OUT) {
                getSystemService(NotificationManager.class).cancelAll();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else if (state == SessionViewModel.State.ACTIVE) {
                DeviceRegistration.sync(this);
            } else if (state == SessionViewModel.State.LOGOUT_ERROR) {
                Toast.makeText(this, R.string.sign_out_error, Toast.LENGTH_LONG).show();
            }
        });
    }

    public void openTab(int tab) {
        binding.navigation.setSelectedItemId(tab);
        showTab(tab);
    }

    private void showTab(int tab) {
        if (tab == selectedTab) {
            return;
        }
        hideKeyboard();
        selectedTab = tab;
        updateNavigation();
        String tag = getResources().getResourceEntryName(tab);
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.destination);
        if (current != null && tag.equals(current.getTag())) {
            return;
        }
        Fragment destination;
        if (tab == R.id.tab_jobs) {
            destination = new JobsFragment();
        } else if (tab == R.id.tab_assignments) {
            destination = new AssignmentsFragment();
        } else if (tab == R.id.tab_notes) {
            destination = new NotesFragment();
        } else {
            destination = new HomeFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.destination, destination, tag)
                .commit();
    }

    public void openDetail(Fragment detail) {
        FragmentManager manager = getSupportFragmentManager();
        if (openingDetail || manager.isStateSaved()) {
            return;
        }
        hideKeyboard();
        openingDetail = true;
        manager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.destination, detail)
                .addToBackStack(null)
                .commit();
    }

    private void renderCacheStatus() {
        CacheState state = dashboard.cacheState().getValue();
        boolean error = state == CacheState.ERROR;
        int text = 0;
        if (state == CacheState.LOADING) {
            text = R.string.loading_cache;
        } else if (state == CacheState.REFRESHING) {
            text = dashboard.isRemote() ? R.string.refreshing_backend : R.string.refreshing_cache;
        } else if (error) {
            text = dashboard.isRemote() ? R.string.backend_error_retry : R.string.cache_error_retry;
        } else if (offline) {
            text = dashboard.isRemote() ? R.string.offline_backend : R.string.offline_cache;
        }
        binding.cacheStatus.setVisibility(text == 0 ? View.GONE : View.VISIBLE);
        binding.cacheStatus.setClickable(error);
        binding.cacheStatus.setFocusable(error);
        if (text != 0) {
            binding.cacheStatus.setText(text);
        }
    }

    private void restoreFilters(Bundle state) {
        dashboard.jobFilters.query = state.getString("jobs_query", "");
        dashboard.assignmentFilters.course = state.getString("assignment_course", "");
        dashboard.assignmentFilters.status = DeadlineStatus.valueOf(state.getString("assignment_status", "ALL"));
        dashboard.noteFilters.query = state.getString("notes_query", "");
        dashboard.noteFilters.course = state.getString("notes_course", "");
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
            WindowCompat.getInsetsController(getWindow(), focused).hide(WindowInsetsCompat.Type.ime());
        }
    }

    private void updateNavigation() {
        boolean detail = getSupportFragmentManager().getBackStackEntryCount() > 0;
        binding.navigation.setVisibility(detail ? View.GONE : View.VISIBLE);
        backToHome.setEnabled(detail || selectedTab != R.id.tab_home);
        ViewCompat.requestApplyInsets(binding.getRoot());
    }

    public void openReminderSettings() {
        reminders.show();
    }

    public void signOut() {
        session.signOut();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(SELECTED_TAB, selectedTab);
        outState.putString("jobs_query", dashboard.jobFilters.query);
        outState.putString("assignment_course", dashboard.assignmentFilters.course);
        outState.putString("assignment_status", dashboard.assignmentFilters.status.name());
        outState.putString("notes_query", dashboard.noteFilters.query);
        outState.putString("notes_course", dashboard.noteFilters.course);
        super.onSaveInstanceState(outState);
    }
}
