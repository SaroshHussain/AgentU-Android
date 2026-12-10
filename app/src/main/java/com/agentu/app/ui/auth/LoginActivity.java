package com.agentu.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.databinding.ActivityLoginBinding;
import com.agentu.app.utils.AgentRows;
import com.agentu.app.utils.SystemBars;
import com.agentu.app.viewmodel.SessionViewModel;
import com.agentu.app.viewmodel.SessionViewModel.State;

public final class LoginActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        SessionViewModel session = new ViewModelProvider(this).get(SessionViewModel.class);
        splash.setKeepOnScreenCondition(() -> {
            State state = session.state().getValue();
            return state == State.CHECKING || state == State.ACTIVE;
        });

        ActivityLoginBinding binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setAccessibilityHeading(binding.loginTitle, true);
        SystemBars.apply(getWindow(), binding.getRoot(), null);
        AgentRows.bind(binding.jobs, R.drawable.ic_jobs, R.string.jobs_agent, R.string.jobs_description, null);
        AgentRows.bind(binding.assignments, R.drawable.ic_assignments, R.string.assignments_agent,
                R.string.assignments_description, null);
        AgentRows.bind(binding.notes, R.drawable.ic_notes, R.string.study_notes, R.string.notes_description, null);

        BackendConfig backend = BackendConfig.configured();
        boolean googleReady = backend != null && backend.googleReady();
        if (googleReady) {
            GoogleAuthorization google = new GoogleAuthorization(this, backend,
                    code -> session.exchangeGoogleCode(backend, code), session::googleAuthorizationFailed);
            binding.googleLogin.setOnClickListener(view -> {
                if (session.canStartSignIn()) {
                    google.start();
                }
            });
            binding.loginPrivacy.setText(R.string.backend_login_privacy);
        }

        binding.demoLogin.setOnClickListener(view -> session.signIn());
        session.state().observe(this, state -> {
            if (state == State.ACTIVE) {
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
                return;
            }
            binding.demoLogin.setEnabled(session.canStartSignIn());
            binding.googleLogin.setEnabled(googleReady && session.canStartSignIn());
            int message = state == State.OPENING ? R.string.opening_demo
                    : state == State.OPENING_GOOGLE ? R.string.opening_google
                    : state == State.LOGIN_ERROR ? R.string.session_error
                    : state == State.OAUTH_ERROR ? R.string.google_login_error : 0;
            binding.sessionStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
            if (message != 0) {
                binding.sessionStatus.setText(message);
            }
        });
    }
}
