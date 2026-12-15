package com.agentu.app.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.agentu.app.data.local.AgentDatabase;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.data.remote.BackendFailure;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.data.repository.CachedDashboardRepository;
import com.agentu.app.data.repository.DashboardRepository;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class DashboardViewModel extends AndroidViewModel {
    public enum CacheState { LOADING, REFRESHING, READY, ERROR, SIGN_IN_REQUIRED }

    public static final class Filters {
        public String query = "";
        public String course = "";
        public String category = "";
        public DeadlineStatus status = DeadlineStatus.ALL;
    }

    public static final class Generation {
        public final boolean running;
        public final String noteId;

        private Generation(boolean running, String noteId) {
            this.running = running;
            this.noteId = noteId;
        }
    }

    private final DashboardRepository repository;
    private final boolean remote;
    private final MutableLiveData<DashboardSnapshot> dashboard = new MutableLiveData<>();
    private final MutableLiveData<CacheState> cacheState = new MutableLiveData<>();
    private final MutableLiveData<Generation> generation = new MutableLiveData<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private boolean cleared;

    public final Filters jobFilters = new Filters();
    public final Filters assignmentFilters = new Filters();
    public final Filters noteFilters = new Filters();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        RemoteSession session = RemoteSession.active();
        remote = session != null;
        repository = remote ? session.repository()
                : new CachedDashboardRepository(AgentDatabase.get(application), Clock.systemUTC());
        updateCache(repository::load, CacheState.LOADING);
    }

    public boolean isRemote() {
        return remote;
    }

    public LiveData<DashboardSnapshot> dashboard() {
        return dashboard;
    }

    public LiveData<CacheState> cacheState() {
        return cacheState;
    }

    public void refresh() {
        updateCache(repository::refresh, CacheState.REFRESHING);
    }

    public void reloadSnapshot() {
        updateCache(repository::reloadSnapshot, CacheState.REFRESHING);
    }

    public void refreshJobs() {
        updateCache(repository::refreshJobs, CacheState.REFRESHING);
    }

    public void retryCache() {
        if (dashboard.getValue() == null) {
            updateCache(repository::load, CacheState.LOADING);
        } else {
            refresh();
        }
    }

    private void updateCache(Supplier<DashboardSnapshot> operation, CacheState loading) {
        CacheState current = cacheState.getValue();
        if (current == CacheState.LOADING || current == CacheState.REFRESHING) {
            return;
        }
        cacheState.setValue(loading);
        io.execute(() -> {
            try {
                DashboardSnapshot snapshot = operation.get();
                publish(() -> {
                    dashboard.setValue(snapshot);
                    cacheState.setValue(CacheState.READY);
                });
            } catch (RuntimeException exception) {
                reportFailure(exception);
            }
        });
    }

    public List<String> activeCourses() {
        return repository.activeCourses();
    }

    public List<String> courses() {
        return repository.courses();
    }

    public Map<String, String> courseFolders() {
        return repository.courseFolders();
    }

    public Map<String, String> enrolledCourseFolders() {
        return repository.enrolledCourseFolders();
    }

    public List<LectureMaterial> materials() {
        return repository.materials();
    }

    public LiveData<Generation> generation() {
        return generation;
    }

    public void clearGenerationResult() {
        Generation current = generation.getValue();
        if (current != null && !current.running) {
            generation.setValue(null);
        }
    }

    public void generate(LectureMaterial material) {
        Generation current = generation.getValue();
        if (material == null || !material.isSupported() || (current != null && current.running)) {
            return;
        }
        generation.setValue(new Generation(true, null));
        io.execute(() -> {
            try {
                String id = repository.generateNote(material.id);
                DashboardSnapshot snapshot = id == null ? null : repository.load();
                publish(() -> {
                    if (snapshot != null) {
                        dashboard.setValue(snapshot);
                    }
                    generation.setValue(new Generation(false, id));
                });
            } catch (RuntimeException exception) {
                reportFailure(exception);
                publish(() -> generation.setValue(new Generation(false, null)));
            }
        });
    }

    public void retryDriveSave(String id) {
        updateCache(() -> {
            repository.retryDriveSave(id);
            return repository.load();
        }, CacheState.REFRESHING);
    }

    private void reportFailure(RuntimeException exception) {
        if (exception instanceof BackendFailure) {
            BackendFailure failure = (BackendFailure) exception;
            Log.w("AgentUSync", failure.getMessage());
            publish(() -> cacheState.setValue(failure.requiresSignIn() ? CacheState.SIGN_IN_REQUIRED : CacheState.ERROR));
        } else {
            Log.e("AgentU", "Could not update saved data", exception);
            publish(() -> cacheState.setValue(CacheState.ERROR));
        }
    }

    private void publish(Runnable action) {
        main.post(() -> {
            if (!cleared) {
                action.run();
            }
        });
    }

    @Override
    protected void onCleared() {
        cleared = true;
        main.removeCallbacksAndMessages(null);
        io.shutdown();
    }
}
