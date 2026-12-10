package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class RegisterActivity extends AppCompatActivity {

    private static final String STATE_PHONE_VERIFICATION_ID = "phone_verification_id";
    private static final String STATE_PHONE_CODE_SENT = "phone_code_sent";
    private static final String STATE_EMAIL_CODE_SENT = "email_code_sent";
    private static final String STATE_EMAIL_OTP_VERIFIED = "email_otp_verified";

    private EditText nameInput, addressInput, phoneInput, emailInput, passwordInput;
    private EditText phoneCodeInput, emailCodeInput;
    private TextInputLayout phoneCodeLayout, emailCodeLayout;
    private MaterialButton sendPhoneCodeButton, sendEmailCodeButton, completeButton;
    private TextView loginLink;
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private String phoneVerificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private PhoneAuthCredential autoVerifiedPhoneCredential;
    private PhoneAuthProvider.OnVerificationStateChangedCallbacks phoneCallbacks;
    private boolean phoneCodeSent;
    private boolean emailCodeSent;
    private boolean emailOtpVerified;
    private boolean completingRegistration;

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
        phoneCodeInput = findViewById(R.id.editTextPhoneCode);
        emailCodeInput = findViewById(R.id.editTextEmailCode);
        phoneCodeLayout = findViewById(R.id.layoutPhoneCode);
        emailCodeLayout = findViewById(R.id.layoutEmailCode);
        sendPhoneCodeButton = findViewById(R.id.buttonSendPhoneCode);
        sendEmailCodeButton = findViewById(R.id.buttonSendEmailCode);
        completeButton = findViewById(R.id.buttonCompleteRegistration);
        loginLink = findViewById(R.id.textViewLogin);

        createPhoneCallbacks();
        if (savedInstanceState != null) {
            phoneVerificationId = savedInstanceState.getString(STATE_PHONE_VERIFICATION_ID);
            phoneCodeSent = savedInstanceState.getBoolean(STATE_PHONE_CODE_SENT);
            emailCodeSent = savedInstanceState.getBoolean(STATE_EMAIL_CODE_SENT);
            emailOtpVerified = savedInstanceState.getBoolean(STATE_EMAIL_OTP_VERIFIED);
            if (phoneCodeSent) phoneCodeLayout.setVisibility(View.VISIBLE);
            if (emailCodeSent) emailCodeLayout.setVisibility(View.VISIBLE);
            phoneInput.setEnabled(!phoneCodeSent);
            emailInput.setEnabled(!emailCodeSent);
            sendPhoneCodeButton.setText(phoneCodeSent ? "Resend phone OTP" : "Send phone OTP");
            sendEmailCodeButton.setText(emailCodeSent ? "Resend email OTP" : "Send email OTP");
            updateCompleteButton();
        }

        sendPhoneCodeButton.setOnClickListener(v -> sendPhoneCode());
        sendEmailCodeButton.setOnClickListener(v -> sendEmailCode());
        completeButton.setOnClickListener(v -> verifyBothCodesAndCreateAccount());
        loginLink.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
    }

    private void createPhoneCallbacks() {
        phoneCallbacks = new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            @Override
            public void onVerificationCompleted(PhoneAuthCredential credential) {
                autoVerifiedPhoneCredential = credential;
                phoneCodeSent = true;
                phoneCodeLayout.setVisibility(View.VISIBLE);
                phoneInput.setEnabled(false);
                if (credential.getSmsCode() != null) phoneCodeInput.setText(credential.getSmsCode());
                sendPhoneCodeButton.setEnabled(true);
                sendPhoneCodeButton.setText("Resend phone OTP");
                updateCompleteButton();
                Toast.makeText(RegisterActivity.this, "Phone number verified.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onVerificationFailed(FirebaseException exception) {
                sendPhoneCodeButton.setEnabled(true);
                sendPhoneCodeButton.setText(phoneCodeSent ? "Resend phone OTP" : "Send phone OTP");
                String message = phoneErrorMessage(exception);
                Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onCodeSent(String verificationId, PhoneAuthProvider.ForceResendingToken token) {
                phoneVerificationId = verificationId;
                resendToken = token;
                phoneCodeSent = true;
                phoneCodeLayout.setVisibility(View.VISIBLE);
                phoneInput.setEnabled(false);
                sendPhoneCodeButton.setEnabled(true);
                sendPhoneCodeButton.setText("Resend phone OTP");
                updateCompleteButton();
                Toast.makeText(RegisterActivity.this, "SMS code sent.", Toast.LENGTH_SHORT).show();
            }
        };
    }

    private String phoneErrorMessage(FirebaseException exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Phone OTP failed: no internet connection. Check your connection and retry.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_PHONE_NUMBER".equals(code)) {
                return "Phone OTP failed: enter a valid number with country code, such as +91 9876543210.";
            }
            if ("ERROR_APP_NOT_AUTHORIZED".equals(code)) {
                return "Phone OTP setup error: add this Android app's SHA-256 fingerprint in Firebase Project Settings.";
            }
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Phone OTP is disabled. Enable the Phone provider in Firebase Authentication.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code) || "ERROR_QUOTA_EXCEEDED".equals(code)) {
                return "Firebase temporarily limited SMS requests. Wait and retry, or use a Firebase test phone number.";
            }
            return "Phone OTP failed (" + code + "). Check Firebase Phone provider and app verification settings.";
        }
        return "Phone OTP failed. Check the phone number, internet connection, and Firebase Phone provider settings.";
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
        if (!phone.matches("^\\+[1-9][0-9]{7,14}$")) {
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

    private void sendPhoneCode() {
        if (!validateDetails()) return;
        sendPhoneCodeButton.setEnabled(false);
        sendPhoneCodeButton.setText("Sending…");
        PhoneAuthOptions.Builder optionsBuilder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(normalizedPhone())
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(phoneCallbacks);
        if (resendToken != null) optionsBuilder.setForceResendingToken(resendToken);
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build());
    }

    private void sendEmailCode() {
        if (!validateDetails()) return;
        String url = getString(R.string.supabase_url).trim();
        String publishableKey = getString(R.string.supabase_publishable_key).trim();
        if (url.isEmpty() || publishableKey.isEmpty()) {
            Toast.makeText(this, "Add your Supabase URL and publishable key in local.properties, then rebuild.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        sendEmailCodeButton.setEnabled(false);
        sendEmailCodeButton.setText("Sending…");
        String email = emailInput.getText().toString().trim();
        SupabaseEmailOtpClient.sendCode(url, publishableKey, email, (success, message) -> {
            sendEmailCodeButton.setEnabled(true);
            if (success) {
                emailCodeSent = true;
                emailCodeLayout.setVisibility(View.VISIBLE);
                emailInput.setEnabled(false);
                sendEmailCodeButton.setText("Resend email OTP");
                updateCompleteButton();
                Toast.makeText(this, "Email code sent. Check your inbox and spam folder.", Toast.LENGTH_LONG).show();
            } else {
                sendEmailCodeButton.setText(emailCodeSent ? "Resend email OTP" : "Send email OTP");
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateCompleteButton() {
        boolean ready = phoneCodeSent && emailCodeSent;
        completeButton.setVisibility(ready ? View.VISIBLE : View.GONE);
        completeButton.setEnabled(ready && !completingRegistration);
    }

    private void verifyBothCodesAndCreateAccount() {
        if (completingRegistration) return;
        if (!validateDetails()) return;
        String emailCode = emailCodeInput.getText().toString().trim();
        if (!emailCode.matches("^[0-9]{6,8}$")) {
            emailCodeInput.setError("Enter the code from your email");
            emailCodeInput.requestFocus();
            return;
        }

        PhoneAuthCredential selectedPhoneCredential = autoVerifiedPhoneCredential;
        if (selectedPhoneCredential == null) {
            String phoneCode = phoneCodeInput.getText().toString().trim();
            if (TextUtils.isEmpty(phoneVerificationId)) {
                Toast.makeText(this, "Send a new phone code first.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!phoneCode.matches("^[0-9]{6}$")) {
                phoneCodeInput.setError("Enter the 6-digit SMS code");
                phoneCodeInput.requestFocus();
                return;
            }
            selectedPhoneCredential = PhoneAuthProvider.getCredential(phoneVerificationId, phoneCode);
        }
        final PhoneAuthCredential phoneCredential = selectedPhoneCredential;

        completingRegistration = true;
        completeButton.setEnabled(false);
        completeButton.setText("Verifying codes…");
        if (emailOtpVerified) {
            createFirebaseAccount(phoneCredential);
            return;
        }

        String url = getString(R.string.supabase_url).trim();
        String publishableKey = getString(R.string.supabase_publishable_key).trim();
        String email = emailInput.getText().toString().trim();
        SupabaseEmailOtpClient.verifyCode(url, publishableKey, email, emailCode, (success, message) -> {
            if (!success) {
                completingRegistration = false;
                completeButton.setEnabled(true);
                completeButton.setText("Verify both codes and create account");
                emailCodeInput.setError("Check the email code or request a new one");
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
            emailOtpVerified = true;
            createFirebaseAccount(phoneCredential);
        });
    }

    private void createFirebaseAccount(AuthCredential phoneCredential) {
        FirebaseUser currentUser = auth.getCurrentUser();
        String email = emailInput.getText().toString().trim();
        if (currentUser != null && email.equalsIgnoreCase(currentUser.getEmail())) {
            linkPhoneAndSave(currentUser, phoneCredential, false);
            return;
        }
        auth.createUserWithEmailAndPassword(emailInput.getText().toString().trim(),
                        passwordInput.getText().toString())
                .addOnCompleteListener(this, createTask -> {
                    if (!createTask.isSuccessful() || createTask.getResult() == null
                            || createTask.getResult().getUser() == null) {
                        failRegistration("Could not create the account. The email may already be registered.");
                        return;
                    }
                    FirebaseUser user = createTask.getResult().getUser();
                    linkPhoneAndSave(user, phoneCredential, true);
                });
    }

    private void linkPhoneAndSave(FirebaseUser user, AuthCredential phoneCredential,
                                  boolean deleteAccountIfLinkFails) {
        if (normalizedPhone().equals(user.getPhoneNumber())) {
            refreshPhoneTokenAndSave(user);
            return;
        }
        user.linkWithCredential(phoneCredential).addOnCompleteListener(this, linkTask -> {
            if (!linkTask.isSuccessful()) {
                if (deleteAccountIfLinkFails) {
                    user.delete().addOnCompleteListener(this, ignored -> {
                        auth.signOut();
                        failRegistration("Phone verification failed or this number is already linked to another account.");
                    });
                } else {
                    failRegistration("The verified phone could not be linked to this account. Sign in again and retry.");
                }
                return;
            }
            refreshPhoneTokenAndSave(user);
        });
    }

    private void refreshPhoneTokenAndSave(FirebaseUser user) {
        user.getIdToken(true).addOnCompleteListener(this, tokenTask -> {
            if (!tokenTask.isSuccessful()) {
                failRegistration("Phone verified, but Firebase could not refresh your sign-in. Please sign in again.");
                return;
            }
            saveUserProfile(user);
        });
    }

    private void saveUserProfile(FirebaseUser user) {
        String name = nameInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String phone = normalizedPhone();
        String email = emailInput.getText().toString().trim();
        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();

        user.updateProfile(profileUpdate).addOnCompleteListener(this, ignored -> {
            Map<String, Object> profile = new HashMap<>();
            profile.put("name", name);
            profile.put("address", address);
            profile.put("mobile", phone);
            profile.put("email", email);
            profile.put("phoneVerified", true);
            profile.put("emailOtpVerified", true);
            profile.put("createdAt", System.currentTimeMillis());
            firestore.collection("users").document(user.getUid()).set(profile)
                    .addOnSuccessListener(unused -> {
                        startActivity(new Intent(this, MainActivity.class));
                        finish();
                    })
                    .addOnFailureListener(error -> failRegistration(
                            "Your contact details were verified, but the profile could not be saved. Try again."));
        });
    }

    private void failRegistration(String message) {
        completingRegistration = false;
        completeButton.setEnabled(phoneCodeSent && emailCodeSent);
        completeButton.setText("Verify both codes and create account");
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_PHONE_VERIFICATION_ID, phoneVerificationId);
        outState.putBoolean(STATE_PHONE_CODE_SENT, phoneCodeSent);
        outState.putBoolean(STATE_EMAIL_CODE_SENT, emailCodeSent);
        outState.putBoolean(STATE_EMAIL_OTP_VERIFIED, emailOtpVerified);
        super.onSaveInstanceState(outState);
    }
}
