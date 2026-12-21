package com.agentu.app.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.agentu.app.data.remote.ApiDtos.AutomaticNotesState;
import com.agentu.app.data.remote.RemoteSession;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AutomaticNotesViewModel extends ViewModel {
    public static final class State {
        public final AutomaticNotesState data;
        public final boolean loading;
        public final boolean failed;

        private State(AutomaticNotesState data, boolean loading, boolean failed) {
            this.data = data;
            this.loading = loading;
            this.failed = failed;
        }
    }

    private final RemoteSession session = RemoteSession.active();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<State> state = new MutableLiveData<>();

    public LiveData<State> state() {
        return state;
    }

    public void load(String courseId) {
        request(courseId, null);
    }

    public void setEnabled(String courseId, boolean enabled) {
        request(courseId, enabled);
    }

    private void request(String courseId, Boolean enabled) {
        State current = state.getValue();
        if (session == null || (current != null && current.loading)) {
            return;
        }
        AutomaticNotesState last = current == null ? null : current.data;
        state.setValue(new State(last, true, false));
        executor.execute(() -> {
            try {
                var updated = session.repository().automaticNotes(courseId, enabled);
                state.postValue(new State(updated, false, false));
            } catch (RuntimeException failure) {
                state.postValue(new State(last, false, true));
            }
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
