package com.agentu.app.ui.auth;

import android.app.Activity;
import android.app.PendingIntent;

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
                onError.run();
                return;
            }
            try {
                consume(Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.getData()));
            } catch (ApiException exception) {
                onError.run();
            }
        });
    }

    void start() {
        if (requesting) {
            return;
        }
        requesting = true;
        AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(config.googleScopes().stream().map(Scope::new).collect(Collectors.toList()))
                .requestOfflineAccess(config.googleClientId())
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
                        onError.run();
                        return;
                    }
                    consent.launch(new IntentSenderRequest.Builder(pending.getIntentSender()).build());
                })
                .addOnFailureListener(failure -> {
                    requesting = false;
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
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
