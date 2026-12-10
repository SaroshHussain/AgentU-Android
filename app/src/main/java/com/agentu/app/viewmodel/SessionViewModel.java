package com.agentu.app.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.agentu.app.data.local.DemoSession;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.data.remote.RemoteSession;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SessionViewModel extends AndroidViewModel {
    public enum State { CHECKING, SIGNED_OUT, OPENING, OPENING_GOOGLE, OAUTH_ERROR, ACTIVE, CLOSING, LOGIN_ERROR, LOGOUT_ERROR }

    private final MutableLiveData<State> state = new MutableLiveData<>(State.CHECKING);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DemoSession session;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean cleared;

    public SessionViewModel(@NonNull Application application) {
        super(application);
        session = new DemoSession(application);
        executor.execute(() -> state.postValue((RemoteSession.active() != null || session.isActive()) ? State.ACTIVE : State.SIGNED_OUT));
    }

    public LiveData<State> state() {
        return state;
    }

    public void signIn() {
        State current = state.getValue();
        if (current == State.SIGNED_OUT || current == State.LOGIN_ERROR || current == State.OAUTH_ERROR) {
            state.setValue(State.OPENING);
            executor.execute(() -> state.postValue(
                    session.setActive(true) ? State.ACTIVE : State.LOGIN_ERROR));
        }
    }

    public boolean canStartSignIn() {
        State current = state.getValue();
        return current == State.SIGNED_OUT || current == State.LOGIN_ERROR || current == State.OAUTH_ERROR;
    }

    public void googleAuthorizationFailed() {
        if (canStartSignIn()) {
            state.setValue(State.OAUTH_ERROR);
        }
    }

    public void exchangeGoogleCode(BackendConfig config, String code) {
        if (!canStartSignIn()) {
            return;
        }
        if (code == null || code.trim().isEmpty()) {
            googleAuthorizationFailed();
            return;
        }
        state.setValue(State.OPENING_GOOGLE);
        executor.execute(() -> {
            try {
                RemoteSession remote = RemoteSession.start(config, code);
                if (cleared) {
                    remote.invalidate();
                    return;
                }
                main.post(() -> {
                    if (!cleared) {
                        RemoteSession.activate(remote);
                        state.setValue(State.ACTIVE);
                    }
                });
            } catch (RuntimeException exception) {
                state.postValue(State.OAUTH_ERROR);
            }
        });
    }

    public void signOut() {
        State current = state.getValue();
        if (current == State.ACTIVE || current == State.LOGOUT_ERROR) {
            RemoteSession remote = RemoteSession.detach();
            if (remote != null) {
                state.setValue(State.SIGNED_OUT);
                executor.execute(remote::invalidate);
                return;
            }
            state.setValue(State.CLOSING);
            executor.execute(() -> state.postValue(
                    session.setActive(false) ? State.SIGNED_OUT : State.LOGOUT_ERROR));
        }
    }

    @Override
    protected void onCleared() {
        cleared = true;
        executor.shutdown();
    }
}
