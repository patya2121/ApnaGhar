package com.example.apnaghar;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/** Creates an account with email/password; phone verification is optional and happens in Profile. */
public class RegisterActivity extends AppCompatActivity {

    private EditText nameInput, addressInput, phoneInput, emailInput, passwordInput;
    private MaterialButton createAccountButton;
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        nameInput = findViewById(R.id.editTextName);
        addressInput = findViewById(R.id.editTextAddress);
        phoneInput = findViewById(R.id.editTextPhone);
        emailInput = findViewById(R.id.editTextEmail);
        passwordInput = findViewById(R.id.editTextPassword);
        createAccountButton = findViewById(R.id.buttonCompleteRegistration);

        createAccountButton.setText("Create account");
        createAccountButton.setVisibility(android.view.View.VISIBLE);
        createAccountButton.setOnClickListener(v -> createAccount());
        findViewById(R.id.textViewLogin).setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));
    }

    private boolean validateDetails() {
        String name = nameInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String phone = normalizedPhone();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (name.length() < 2 || name.length() > 80) {
            nameInput.setError("Enter your name (2 to 80 characters)");
            nameInput.requestFocus();
            return false;
        }
        if (address.length() < 5 || address.length() > 250) {
            addressInput.setError("Enter your full address");
            addressInput.requestFocus();
            return false;
        }
        if (!phone.isEmpty() && !phone.matches("^\\+[1-9][0-9]{7,14}$")) {
            phoneInput.setError("Use international format, for example +91 9876543210");
            phoneInput.requestFocus();
            return false;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            emailInput.requestFocus();
            return false;
        }
        if (password.length() < 6) {
            passwordInput.setError("Use at least 6 characters");
            passwordInput.requestFocus();
            return false;
        }
        return true;
    }

    private String normalizedPhone() {
        return phoneInput.getText().toString().trim().replaceAll("[\\s()-]", "");
    }

    private void createAccount() {
        if (!validateDetails()) return;
        createAccountButton.setEnabled(false);
        createAccountButton.setText("Creating account…");
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String phone = normalizedPhone();

        auth.createUserWithEmailAndPassword(email, passwordInput.getText().toString())
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful() || task.getResult() == null
                            || task.getResult().getUser() == null) {
                        createAccountButton.setEnabled(true);
                        createAccountButton.setText("Create account");
                        Toast.makeText(this, registrationErrorMessage(task.getException()),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    FirebaseUser user = task.getResult().getUser();
                    UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                            .setDisplayName(name)
                            .build();
                    user.updateProfile(profileUpdate);

                    Map<String, Object> profile = new HashMap<>();
                    profile.put("name", name);
                    profile.put("address", address);
                    profile.put("mobile", phone);
                    profile.put("email", email);
                    profile.put("phoneVerified", false);
                    profile.put("createdAt", System.currentTimeMillis());
                    firestore.collection("users").document(user.getUid()).set(profile)
                            .addOnFailureListener(error -> Toast.makeText(getApplicationContext(),
                                    "Account created. Profile details will sync when your connection is available.",
                                    Toast.LENGTH_LONG).show());
                    // Auth has created the account. Do not block on the Firestore profile acknowledgement.
                    openHome();
                });
    }

    private String registrationErrorMessage(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "No internet connection. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Email/password sign-up is disabled. Enable it in Firebase Authentication.";
            }
            if ("ERROR_INVALID_EMAIL".equals(code)) return "Enter a valid email address.";
            if ("ERROR_WEAK_PASSWORD".equals(code)) return "Choose a password with at least 6 characters.";
            if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)) {
                return "An account already uses this email. Sign in instead.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return "Firebase temporarily limited sign-up. Wait a little and try again.";
            }
            return "Firebase could not create the account (" + code + "). Check Authentication settings.";
        }
        return "Firebase could not create the account. Check your connection and account details.";
    }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
