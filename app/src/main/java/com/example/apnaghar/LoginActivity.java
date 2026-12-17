package com.example.apnaghar;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.SignInButton;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "ApnaGharLogin";

    private EditText editTextEmail;
    private EditText editTextPassword;
    private Button buttonLogin;
    private TextView textViewRegister;
    private SignInButton googleSignInButton;
    private FirebaseAuth auth;
    private GoogleSignInClient googleSignInClient;

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                    setGoogleSignInEnabled(true);
                    return;
                }
                try {
                    GoogleSignInAccount account = GoogleSignIn.getSignedInAccountFromIntent(result.getData())
                            .getResult(ApiException.class);
                    if (account.getIdToken() == null) {
                        setGoogleSignInEnabled(true);
                        Toast.makeText(this, "Google sign-in could not start. Please try again.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    signInWithGoogleToken(account.getIdToken());
                } catch (ApiException exception) {
                    Log.w(TAG, "Google sign-in failed", exception);
                    setGoogleSignInEnabled(true);
                    Toast.makeText(this, "Google sign-in failed. Please try again.", Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();
        editTextEmail = findViewById(R.id.editTextEmail);
        editTextPassword = findViewById(R.id.editTextPassword);
        buttonLogin = findViewById(R.id.buttonLogin);
        textViewRegister = findViewById(R.id.textViewRegister);
        googleSignInButton = findViewById(R.id.googleSignInButton);

        String webClientId = getGoogleWebClientIdForCurrentProject();
        if (webClientId == null) {
            // The current Firebase config has no matching OAuth client. Never
            // attempt Google sign-in using the previous project's client ID.
            googleSignInButton.setVisibility(android.view.View.GONE);
        } else {
            GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(webClientId)
                    .requestEmail()
                    .build();
            googleSignInClient = GoogleSignIn.getClient(this, options);
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            openMain();
            return;
        }

        buttonLogin.setOnClickListener(v -> loginWithEmail());
        googleSignInButton.setOnClickListener(v -> {
            setGoogleSignInEnabled(false);
            googleSignInLauncher.launch(googleSignInClient.getSignInIntent());
        });
        textViewRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void loginWithEmail() {
        String email = editTextEmail.getText().toString().trim();
        String password = editTextPassword.getText().toString();
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            editTextEmail.setError("Enter a valid email address");
            editTextEmail.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            editTextPassword.setError("Enter your password");
            editTextPassword.requestFocus();
            return;
        }

        setEmailLoginEnabled(false);
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                openMain();
            } else {
                setEmailLoginEnabled(true);
                Toast.makeText(this, authErrorMessage(task.getException()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private String getGoogleWebClientIdForCurrentProject() {
        int clientIdResource = getResources().getIdentifier(
                "default_web_client_id", "string", getPackageName());
        int projectNumberResource = getResources().getIdentifier(
                "gcm_defaultSenderId", "string", getPackageName());
        if (clientIdResource == 0 || projectNumberResource == 0) return null;

        String clientId = getString(clientIdResource).trim();
        String projectNumber = getString(projectNumberResource).trim();
        if (clientId.isEmpty() || projectNumber.isEmpty()
                || !clientId.startsWith(projectNumber + "-")
                || !clientId.endsWith(".apps.googleusercontent.com")) return null;
        return clientId;
    }

    private void signInWithGoogleToken(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        auth.signInWithCredential(credential).addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                openMain();
            } else {
                setGoogleSignInEnabled(true);
                Toast.makeText(this, authErrorMessage(task.getException()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private String authErrorMessage(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "No internet connection. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Email/password sign-in is disabled. Enable it in Firebase Authentication.";
            }
            if ("ERROR_USER_NOT_FOUND".equals(code) || "ERROR_WRONG_PASSWORD".equals(code)
                    || "ERROR_INVALID_CREDENTIAL".equals(code)
                    || "ERROR_INVALID_LOGIN_CREDENTIAL".equals(code)) {
                return "Email/password is incorrect, or this account has not been created in the current Firebase project.";
            }
            if ("ERROR_USER_DISABLED".equals(code)) {
                return "This account is disabled. Contact the app administrator.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return "Too many sign-in attempts. Wait a little and try again.";
            }
            return "Firebase sign-in failed (" + code + "). Check the current project's Authentication settings.";
        }
        return "We couldn't sign you in. Check your connection and account details.";
    }

    private void setEmailLoginEnabled(boolean enabled) {
        buttonLogin.setEnabled(enabled);
        buttonLogin.setText(enabled ? "Sign in" : "Signing in…");
    }

    private void setGoogleSignInEnabled(boolean enabled) {
        if (googleSignInButton != null) googleSignInButton.setEnabled(enabled);
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
