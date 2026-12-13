package com.agentu.app.viewmodel;

import android.app.Application;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.agentu.app.data.model.AssignmentDetails;
import com.agentu.app.data.model.AssignmentDetails.SolutionStatus;
import com.agentu.app.data.remote.BackendFailure;
import com.agentu.app.data.remote.RemoteSession;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class AssignmentDetailsViewModel extends AndroidViewModel {

    public enum DetailState { DEMO, LOADING, READY, FAILED }

    public enum SolutionState { IDLE, GENERATING, READY, FAILED, CHECK_LATER, SAVING, SAVED, SAVE_FAILED }

    private static final long POLL_INTERVAL_MS = 2000;
    private static final long POLL_LIMIT_NANOS = TimeUnit.SECONDS.toNanos(90);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<AssignmentDetails> details = new MutableLiveData<>();
    private final MutableLiveData<DetailState> detailState = new MutableLiveData<>(DetailState.LOADING);
    private final MutableLiveData<SolutionState> solution = new MutableLiveData<>(SolutionState.IDLE);
    private final MutableLiveData<Boolean> saveRequested = new MutableLiveData<>(false);
    private RemoteSession session;
    private String assignmentId;
    private volatile boolean closed;

    public AssignmentDetailsViewModel(Application application) {
        super(application);
    }

    public void connect(@Nullable RemoteSession session, String assignmentId) {
        if (assignmentId.equals(this.assignmentId) && this.session == session) {
            return;
        }
        this.session = session;
        this.assignmentId = assignmentId;
        if (session == null) {
            detailState.setValue(DetailState.DEMO);
        } else {
            loadDetails();
        }
    }

    public void retryDetails() {
        if (detailState.getValue() == DetailState.FAILED) {
            loadDetails();
        }
    }

    private void loadDetails() {
        detailState.setValue(DetailState.LOADING);
        RemoteSession account = session;
        String id = assignmentId;
        worker.execute(() -> {
            try {
                AssignmentDetails result = account.assignmentDetails(id);
                deliver(account, () -> {
                    details.setValue(result);
                    detailState.setValue(DetailState.READY);
                });
            } catch (BackendFailure failure) {
                deliver(account, () -> detailState.setValue(DetailState.FAILED));
            }
        });
    }

    public void generateOrSave() {
        SolutionState state = solution.getValue();
        if (session == null || state == SolutionState.GENERATING || state == SolutionState.SAVING
                || Boolean.TRUE.equals(saveRequested.getValue())) {
            return;
        }
        if (state == SolutionState.READY || state == SolutionState.SAVED || state == SolutionState.SAVE_FAILED) {
            saveRequested.setValue(true);
            return;
        }
        solution.setValue(SolutionState.GENERATING);
        RemoteSession account = session;
        String id = assignmentId;
        worker.execute(() -> {
            try {
                SolutionStatus progress = account.startAssignmentSolution(id);
                long deadline = System.nanoTime() + POLL_LIMIT_NANOS;
                while (progress == SolutionStatus.QUEUED || progress == SolutionStatus.RUNNING) {
                    if (System.nanoTime() >= deadline) {
                        deliver(account, () -> solution.setValue(SolutionState.CHECK_LATER));
                        return;
                    }
                    Thread.sleep(POLL_INTERVAL_MS);
                    progress = account.assignmentSolutionStatus(id);
                }
                boolean ready = progress == SolutionStatus.DONE;
                deliver(account, () -> {
                    solution.setValue(ready ? SolutionState.READY : SolutionState.FAILED);
                    if (ready) {
                        saveRequested.setValue(true);
                    }
                });
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (BackendFailure failure) {
                deliver(account, () -> solution.setValue(SolutionState.FAILED));
            }
        });
    }

    public void consumeSaveRequest() {
        saveRequested.setValue(false);
    }

    public void saveSolution(Uri destination) {
        if (session == null || solution.getValue() == SolutionState.SAVING) {
            return;
        }
        solution.setValue(SolutionState.SAVING);
        RemoteSession account = session;
        String id = assignmentId;
        worker.execute(() -> {
            try {
                byte[] document = account.assignmentSolutionDocument(id);
                if (closed || RemoteSession.active() != account) {
                    return;
                }
                try (var output = getApplication().getContentResolver().openOutputStream(destination, "wt")) {
                    if (output == null) {
                        throw new IOException("Selected document could not be opened");
                    }
                    output.write(document);
                }
                deliver(account, () -> solution.setValue(SolutionState.SAVED));
            } catch (IOException | RuntimeException failure) {
                deliver(account, () -> solution.setValue(SolutionState.SAVE_FAILED));
            }
        });
    }

    private void deliver(RemoteSession account, Runnable result) {
        main.post(() -> {
            if (!closed && session == account && RemoteSession.active() == account) {
                result.run();
            }
        });
    }

    public LiveData<AssignmentDetails> details() { return details; }
    public LiveData<DetailState> detailState() { return detailState; }
    public LiveData<SolutionState> solution() { return solution; }
    public LiveData<Boolean> saveRequested() { return saveRequested; }

    @Override
    protected void onCleared() {
        closed = true;
        worker.shutdownNow();
    }
}
