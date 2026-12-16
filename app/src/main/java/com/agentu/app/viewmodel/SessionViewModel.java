package com.agentu.app.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.agentu.app.BuildConfig;
import com.agentu.app.data.local.DemoSession;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.data.remote.BackendFailure;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.data.remote.RemoteSessionStorage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SessionViewModel extends AndroidViewModel {
    public enum State { CHECKING, SIGNED_OUT, OPENING, OPENING_GOOGLE, OAUTH_ERROR, CONNECT_ACCOUNTS, CONNECTING_ACCOUNTS, CONNECTION_ERROR, ACTIVE, CLOSING, LOGIN_ERROR, LOGOUT_ERROR }

    private final MutableLiveData<State> state = new MutableLiveData<>(State.CHECKING);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean cleared;
    private List<String> grantedScopes = Collections.emptyList();

    public SessionViewModel(@NonNull Application application) {
        super(application);
        executor.execute(() -> {
            if (RemoteSession.active() != null) {
                state.postValue(State.ACTIVE);
                return;
            }
            BackendConfig config = BackendConfig.configured();
            if (BackendConfig.allowsDemo(BuildConfig.DEBUG, config) && demoSession().isActive()) {
                state.postValue(State.ACTIVE);
                return;
            }
            restoreSavedSession(application, config);
        });
    }

    private void restoreSavedSession(Application application, BackendConfig config) {
        String token;
        try {
            token = RemoteSessionStorage.load(application);
        } catch (RuntimeException failure) {
            Log.w("AgentUAuth", "Saved backend session could not be decrypted");
            try {
                RemoteSessionStorage.clear(application);
            } catch (RuntimeException clearFailure) {
                Log.w("AgentUAuth", "Unreadable backend session could not be removed from this device");
            }
            state.postValue(State.SIGNED_OUT);
            return;
        }
        if (token == null) {
            state.postValue(State.SIGNED_OUT);
            return;
        }
        try {
            RemoteSession restored = RemoteSession.restore(config, token);
            if (cleared) {
                return;
            }
            main.post(() -> {
                if (!cleared) {
                    RemoteSession.activate(restored);
                    grantedScopes = restored.grantedScopes();
                    state.setValue(State.ACTIVE);
                }
            });
        } catch (RuntimeException failure) {
            if (failure instanceof BackendFailure && ((BackendFailure) failure).requiresSignIn()) {
                try {
                    RemoteSessionStorage.clear(application);
                } catch (RuntimeException clearFailure) {
                    Log.w("AgentUAuth", "Expired backend session could not be removed from this device");
                }
            }
            if (failure instanceof BackendFailure) {
                int status = ((BackendFailure) failure).httpStatus();
                Log.w("AgentUAuth", status == 0 ? "Saved backend session could not be verified"
                        : "Saved backend session returned HTTP " + status);
            } else {
                Log.w("AgentUAuth", "Saved backend session could not be restored");
            }
            state.postValue(State.SIGNED_OUT);
        }
    }

    public LiveData<State> state() {
        return state;
    }

    public void signIn() {
        if (!BackendConfig.allowsDemo(BuildConfig.DEBUG, BackendConfig.configured())) {
            return;
        }
        State current = state.getValue();
        if (current == State.SIGNED_OUT || current == State.LOGIN_ERROR || current == State.OAUTH_ERROR) {
            state.setValue(State.OPENING);
            executor.execute(() -> state.postValue(
                    demoSession().setActive(true) ? State.ACTIVE : State.LOGIN_ERROR));
        }
    }

    public boolean canStartSignIn() {
        State current = state.getValue();
        return current == State.SIGNED_OUT || current == State.LOGIN_ERROR || current == State.OAUTH_ERROR;
    }

    public boolean canReviewConnections() {
        State current = state.getValue();
        return current == State.CONNECT_ACCOUNTS || current == State.CONNECTION_ERROR;
    }

    public List<String> grantedScopes() {
        return grantedScopes;
    }

    public void reviewConnections() {
        RemoteSession remote = RemoteSession.active();
        if (state.getValue() == State.ACTIVE && remote != null) {
            grantedScopes = remote.grantedScopes();
            state.setValue(State.CONNECT_ACCOUNTS);
        }
    }

    public void continueToDashboard() {
        if (canReviewConnections() && RemoteSession.active() != null) {
            state.setValue(State.ACTIVE);
        }
    }

    public void googleAuthorizationFailed() {
        if (canReviewConnections()) {
            state.setValue(State.CONNECTION_ERROR);
        } else if (canStartSignIn()) {
            state.setValue(State.OAUTH_ERROR);
        }
    }

    public void exchangeGoogleCode(BackendConfig config, String code, List<String> scopes,
            String name, String email) {
        boolean updating = canReviewConnections();
        if (!canStartSignIn() && !updating) {
            return;
        }
        if (code == null || code.trim().isEmpty()) {
            Log.w("AgentUAuth", "Google authorization returned no server code");
            googleAuthorizationFailed();
            return;
        }
        RemoteSession previous = updating ? RemoteSession.active() : null;
        List<String> granted = scopes == null ? Collections.emptyList() : new ArrayList<>(scopes);
        state.setValue(updating ? State.CONNECTING_ACCOUNTS : State.OPENING_GOOGLE);
        executor.execute(() -> {
            try {
                RemoteSession remote = RemoteSession.exchange(config, code, granted,
                        name != null || previous == null ? name : previous.displayName(),
                        email != null || previous == null ? email : previous.email());
                if (cleared || (previous != null && !previous.sameAccount(remote))) {
                    remote.invalidate();
                    if (!cleared) {
                        state.postValue(State.CONNECTION_ERROR);
                    }
                    return;
                }
                remote.persist(getApplication());
                main.post(() -> {
                    if (!cleared) {
                        RemoteSession.activate(remote);
                        grantedScopes = remote.grantedScopes();
                        state.setValue(State.CONNECT_ACCOUNTS);
                    }
                });
            } catch (RuntimeException exception) {
                if (exception instanceof BackendFailure) {
                    int status = ((BackendFailure) exception).httpStatus();
                    Log.w("AgentUAuth", status == 0 ? "Backend sign-in request could not complete"
                            : "Backend sign-in returned HTTP " + status);
                } else {
                    Log.w("AgentUAuth", "Backend sign-in failed: " + exception.getClass().getSimpleName());
                }
                state.postValue(updating ? State.CONNECTION_ERROR : State.OAUTH_ERROR);
            }
        });
    }

    public void signOut() {
        State current = state.getValue();
        if (current == State.ACTIVE || current == State.LOGOUT_ERROR || canReviewConnections()) {
            RemoteSession remote = RemoteSession.detach();
            if (remote != null) {
                grantedScopes = Collections.emptyList();
                try {
                    RemoteSessionStorage.clear(getApplication());
                } catch (RuntimeException failure) {
                    Log.w("AgentUAuth", "Saved backend session could not be removed from this device");
                }
                state.setValue(State.SIGNED_OUT);
                executor.execute(remote::invalidate);
                return;
            }
            state.setValue(State.CLOSING);
            executor.execute(() -> state.postValue(
                    demoSession().setActive(false) ? State.SIGNED_OUT : State.LOGOUT_ERROR));
        }
    }

    private DemoSession demoSession() {
        return new DemoSession(getApplication());
    }

    @Override
    protected void onCleared() {
        cleared = true;
        executor.shutdown();
    }
}
