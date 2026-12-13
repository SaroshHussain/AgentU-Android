package com.agentu.app.ui.auth;

import android.app.Activity;
import android.app.PendingIntent;
import android.util.Log;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.agentu.app.data.remote.BackendConfig;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;

import java.util.List;
import java.util.stream.Collectors;

final class GoogleAuthorization {
    private static final String TAG = "AgentUAuth";

    interface OnAuthorized {
        void accept(String code, List<String> scopes, String name, String email);
    }

    private final AppCompatActivity activity;
    private final BackendConfig config;
    private final OnAuthorized onCode;
    private final Runnable onError;
    private final ActivityResultLauncher<IntentSenderRequest> consent;
    private boolean requesting;

    GoogleAuthorization(AppCompatActivity activity, BackendConfig config, OnAuthorized onCode, Runnable onError) {
        this.activity = activity;
        this.config = config;
        this.onCode = onCode;
        this.onError = onError;
        consent = activity.registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), result -> {
            requesting = false;
            if (result.getResultCode() != Activity.RESULT_OK) {
                Log.w(TAG, "Google consent returned activity result " + result.getResultCode());
                onError.run();
                return;
            }
            try {
                consume(Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.getData()));
            } catch (ApiException exception) {
                Log.w(TAG, "Google consent failed with Play services status " + exception.getStatusCode());
                onError.run();
            }
        });
    }

    @SuppressWarnings("deprecation")
    void start() {
        if (requesting) {
            return;
        }
        requesting = true;
        AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(config.googleScopes().stream().map(Scope::new).collect(Collectors.toList()))
                // In this deployment the backend keeps Google grants in memory.
                .requestOfflineAccess(config.googleClientId(), true)
                .build();
        Identity.getAuthorizationClient(activity).authorize(request)
                .addOnSuccessListener(result -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    if (!result.hasResolution()) {
                        consume(result);
                        return;
                    }
                    PendingIntent pending = result.getPendingIntent();
                    if (pending == null) {
                        requesting = false;
                        Log.w(TAG, "Google authorization had no consent intent");
                        onError.run();
                        return;
                    }
                    consent.launch(new IntentSenderRequest.Builder(pending.getIntentSender()).build());
                })
                .addOnFailureListener(failure -> {
                    requesting = false;
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        if (failure instanceof ApiException) {
                            Log.w(TAG, "Google authorization failed with Play services status "
                                    + ((ApiException) failure).getStatusCode());
                        } else {
                            Log.w(TAG, "Google authorization failed: " + failure.getClass().getSimpleName());
                        }
                        onError.run();
                    }
                });
    }

    @SuppressWarnings("deprecation")
    private void consume(AuthorizationResult result) {
        requesting = false;
        GoogleSignInAccount account = result.toGoogleSignInAccount();
        onCode.accept(result.getServerAuthCode(), result.getGrantedScopes(),
                account == null ? null : account.getDisplayName(),
                account == null ? null : account.getEmail());
    }
}
