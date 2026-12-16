package com.agentu.app.ui.auth;

import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.BuildConfig;
import com.agentu.app.R;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.databinding.ActivityLoginBinding;
import com.agentu.app.utils.MouseHoverFeedback;
import com.agentu.app.utils.SystemBars;
import com.agentu.app.viewmodel.SessionViewModel;
import com.agentu.app.viewmodel.SessionViewModel.State;

public final class LoginActivity extends AppCompatActivity {
    public static final String REVIEW_CONNECTIONS = "review_connections";
    private ActivityLoginBinding binding;
    private GoogleAuthorization google;
    private BackendConfig backend;
    private ConnectAccountsScreen connections;
    private OnBackPressedCallback connectionsBack;
    private boolean preview;
    private boolean reviewing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        MouseHoverFeedback.install(getWindow());
        StartupOverlay startup = new StartupOverlay(this, splash, savedInstanceState == null);
        SessionViewModel session = new ViewModelProvider(this).get(SessionViewModel.class);
        backend = BackendConfig.configured();
        preview = BackendConfig.allowsDemo(BuildConfig.DEBUG, backend)
                && savedInstanceState != null && savedInstanceState.getBoolean("connect_preview");
        reviewing = getIntent().getBooleanExtra(REVIEW_CONNECTIONS, false)
                || (savedInstanceState != null && savedInstanceState.getBoolean(REVIEW_CONNECTIONS));
        if (backend != null && backend.googleReady()) {
            google = new GoogleAuthorization(this, backend,
                    (code, scopes, name, email) -> session.exchangeGoogleCode(backend, code, scopes, name, email),
                    session::googleAuthorizationFailed);
        }
        connectionsBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (preview && session.canStartSignIn()) {
                    preview = false;
                    renderSession(session, session.state().getValue());
                } else if (session.canReviewConnections()) {
                    if (reviewing) {
                        finish();
                    } else {
                        session.signOut();
                    }
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, connectionsBack);
        session.state().observe(this, state -> startup.whenReady(state, () -> renderSession(session, state)));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("connect_preview", preview);
        state.putBoolean(REVIEW_CONNECTIONS, reviewing);
        super.onSaveInstanceState(state);
    }

    private void showLogin(SessionViewModel session) {
        connections = null;
        connectionsBack.setEnabled(false);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        getWindow().setBackgroundDrawableResource(R.color.home_ivory);
        ViewCompat.setAccessibilityHeading(binding.loginTitle, true);
        SystemBars.apply(getWindow(), binding.getRoot(), null);
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), binding.getRoot())
                .setAppearanceLightStatusBars(true);
        if (google == null && BuildConfig.DEBUG) {
            binding.googleLogin.setText(R.string.demo_login);
            binding.googleLogin.setIcon(null);
            binding.loginPrivacy.setText(R.string.connect_preview);
        }
        binding.googleLogin.setOnClickListener(view -> {
            if (!session.canStartSignIn()) {
                return;
            }
            if (google != null) {
                google.start();
            } else if (BuildConfig.DEBUG) {
                preview = true;
                renderSession(session, session.state().getValue());
            }
        });
    }

    private void showConnections(SessionViewModel session, State state) {
        if (connections == null) {
            binding = null;
            connections = new ConnectAccountsScreen(this, google == null ? null : backend, preview,
                    () -> connectionsBack.handleOnBackPressed(),
                    () -> {
                        if (session.canReviewConnections() && google != null) {
                            google.start();
                        }
                    },
                    () -> {
                        if (session.canReviewConnections() && google != null) {
                            google.requestCoursework(session.grantedScopes());
                        }
                    },
                    () -> {
                        if (preview && BuildConfig.DEBUG) {
                            session.signIn();
                        } else {
                            session.continueToDashboard();
                        }
                    });
            connectionsBack.setEnabled(true);
        }
        connections.render(session.grantedScopes(),
                state == State.CONNECTING_ACCOUNTS || state == State.OPENING,
                state == State.CONNECTION_ERROR || state == State.LOGIN_ERROR);
    }

    private void renderSession(SessionViewModel session, State state) {
        if (state == State.ACTIVE && reviewing && getIntent().hasExtra(REVIEW_CONNECTIONS)) {
            getIntent().removeExtra(REVIEW_CONNECTIONS);
            session.reviewConnections();
            return;
        }
        if (state == State.ACTIVE) {
            Intent intent = new Intent(this, MainActivity.class);
            if (binding == null) {
                // Keep the launch activity in the task until Home has a window to draw into.
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle());
                finish();
                overridePendingTransition(0, 0);
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
            return;
        }
        if (preview || session.canReviewConnections() || state == State.CONNECTING_ACCOUNTS) {
            showConnections(session, state);
            return;
        }
        if (binding == null) {
            showLogin(session);
        }
        binding.googleLogin.setEnabled((google != null || BuildConfig.DEBUG) && session.canStartSignIn());
        int message = state == State.OPENING ? R.string.welcome_signing_in
                : state == State.OPENING_GOOGLE ? R.string.opening_google
                : state == State.LOGIN_ERROR ? R.string.welcome_sign_in_error
                : state == State.OAUTH_ERROR ? R.string.welcome_google_error : 0;
        binding.sessionStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) {
            binding.sessionStatus.setText(message);
        }
    }

}
