package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseApiNotAvailableException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class PhoneLoginActivity extends AppCompatActivity {

    static final String EXTRA_LINK_PHONE_TO_CURRENT_USER = "link_phone_to_current_user";
    private static final String STATE_VERIFICATION_ID = "verification_id";
    private boolean linkPhoneToCurrentUser;
    private View layoutVerificationCode;
    private EditText editTextPhone;
    private EditText editTextVerificationCode;
    private TextView textPhoneError;
    private Button buttonSendCode;
    private Button buttonVerifyCode;
    private FirebaseAuth auth;
    private PhoneAuthProvider.OnVerificationStateChangedCallbacks callbacks;
    private String verificationId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_phone_login);

        auth = FirebaseAuth.getInstance();
        linkPhoneToCurrentUser = getIntent().getBooleanExtra(EXTRA_LINK_PHONE_TO_CURRENT_USER, false);
        if (!linkPhoneToCurrentUser || auth.getCurrentUser() == null) {
            finish();
            return;
        }
        editTextPhone = findViewById(R.id.editTextPhone);
        editTextVerificationCode = findViewById(R.id.editTextVerificationCode);
        layoutVerificationCode = findViewById(R.id.layoutVerificationCode);
        buttonSendCode = findViewById(R.id.buttonSendCode);
        buttonVerifyCode = findViewById(R.id.buttonVerifyCode);
        textPhoneError = findViewById(R.id.textPhoneError);

        if (linkPhoneToCurrentUser) {
            ((android.widget.TextView) findViewById(R.id.textPhoneTitle)).setText("Verify your phone");
            ((android.widget.TextView) findViewById(R.id.textPhoneDescription)).setText(
                    "Confirm your mobile number to publish properties. You can keep browsing without verification.");
            buttonSendCode.setText("Send verification code");
            FirebaseUser user = auth.getCurrentUser();
            if (user != null && user.getPhoneNumber() != null) editTextPhone.setText(user.getPhoneNumber());
        }

        callbacks = new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            @Override
            public void onVerificationCompleted(PhoneAuthCredential credential) {
                finishWithPhoneCredential(credential);
            }

            @Override
            public void onVerificationFailed(FirebaseException exception) {
                buttonSendCode.setEnabled(true);
                buttonSendCode.setText("Send verification code");
                String message = phoneVerificationError(exception);
                textPhoneError.setText(message);
                textPhoneError.setVisibility(View.VISIBLE);
                Toast.makeText(PhoneLoginActivity.this, message, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onCodeSent(String id, PhoneAuthProvider.ForceResendingToken token) {
                verificationId = id;
                buttonSendCode.setEnabled(true);
                buttonSendCode.setText("Send code again");
                layoutVerificationCode.setVisibility(View.VISIBLE);
                editTextVerificationCode.setVisibility(View.VISIBLE);
                buttonVerifyCode.setVisibility(View.VISIBLE);
                editTextVerificationCode.requestFocus();
                Toast.makeText(PhoneLoginActivity.this, "Code sent. Check your messages.", Toast.LENGTH_SHORT).show();
            }
        };

        if (savedInstanceState != null) {
            verificationId = savedInstanceState.getString(STATE_VERIFICATION_ID);
            if (!TextUtils.isEmpty(verificationId)) showCodeEntry();
        }

        buttonSendCode.setOnClickListener(v -> sendVerificationCode());
        buttonVerifyCode.setOnClickListener(v -> verifyCode());
    }

    private void sendVerificationCode() {
        String phoneNumber = editTextPhone.getText().toString().replaceAll("[\\s()-]", "");
        if (!phoneNumber.matches("^\\+[1-9][0-9]{7,14}$")) {
            editTextPhone.setError("Use international format, for example +91 9876543210");
            editTextPhone.requestFocus();
            return;
        }

        buttonSendCode.setEnabled(false);
        buttonSendCode.setText("Sending code…");
        textPhoneError.setVisibility(View.GONE);
        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phoneNumber)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(callbacks)
                .build();
        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void verifyCode() {
        String code = editTextVerificationCode.getText().toString().trim();
        if (TextUtils.isEmpty(verificationId)) {
            Toast.makeText(this, "Request a new code first.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!code.matches("^[0-9]{6}$")) {
            editTextVerificationCode.setError("Enter the 6-digit code");
            editTextVerificationCode.requestFocus();
            return;
        }
        buttonVerifyCode.setEnabled(false);
        buttonVerifyCode.setText("Verifying…");
        finishWithPhoneCredential(PhoneAuthProvider.getCredential(verificationId, code));
    }

    private void finishWithPhoneCredential(PhoneAuthCredential credential) {
        buttonSendCode.setEnabled(false);
        buttonVerifyCode.setEnabled(false);
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            showLinkFailure("Please sign in again before verifying your phone.");
            return;
        }
        Task<AuthResult> authTask = currentUser.linkWithCredential(credential);
        authTask.addOnCompleteListener(this, (Task<AuthResult> task) -> {
            if (task.isSuccessful()) {
                if (linkPhoneToCurrentUser) {
                    FirebaseUser linkedUser = task.getResult() == null
                            ? auth.getCurrentUser() : task.getResult().getUser();
                    if (linkedUser == null) {
                        showLinkFailure("Phone verified, but your account could not be refreshed. Sign in again.");
                        return;
                    }
                    String phone = linkedUser.getPhoneNumber();
                    Map<String, Object> verifiedPhone = new HashMap<>();
                    verifiedPhone.put("mobile", phone);
                    verifiedPhone.put("phoneVerified", true);
                    FirebaseFirestore.getInstance().collection("users").document(linkedUser.getUid())
                            .set(verifiedPhone, SetOptions.merge())
                            .addOnFailureListener(error -> Toast.makeText(getApplicationContext(),
                                    "Phone is verified. Profile details will sync when your connection is available.",
                                    Toast.LENGTH_LONG).show());
                    Toast.makeText(this, "Phone verified. You can now publish properties.", Toast.LENGTH_LONG).show();
                    setResult(RESULT_OK);
                    finish();
                } else {
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                }
            } else {
                buttonSendCode.setEnabled(true);
                buttonVerifyCode.setEnabled(true);
                buttonVerifyCode.setText("Verify code");
                String message = phoneCredentialError(task.getException());
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showLinkFailure(String message) {
        buttonSendCode.setEnabled(true);
        buttonVerifyCode.setEnabled(true);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private String phoneVerificationError(Exception exception) {
        String rawMessage = exception == null ? "" : exception.getMessage();
        if (rawMessage != null && rawMessage.toUpperCase(java.util.Locale.ROOT)
                .contains("OPERATION_NOT_ENABLED")) {
            return "Phone sign-in is disabled in Firebase. In Firebase Console open Authentication → Sign-in method, enable Phone, and save.";
        }
        if (exception instanceof FirebaseNetworkException) {
            return "No internet connection. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_PHONE_NUMBER".equals(code)) {
                return "Enter a valid phone number with country code, for example +91 9876543210.";
            }
            if ("ERROR_APP_NOT_AUTHORIZED".equals(code)) {
                return "Phone OTP setup error: add this app's SHA-1 and SHA-256 fingerprints in Firebase Project Settings.";
            }
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Phone sign-in is disabled. Enable the Phone provider in Firebase Authentication.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code) || "ERROR_QUOTA_EXCEEDED".equals(code)) {
                return "Firebase blocked SMS by quota or billing settings. Check project billing/SMS limits, or use a test phone number.";
            }
            if ("ERROR_MISSING_CLIENT_IDENTIFIER".equals(code)
                    || "ERROR_INVALID_APP_CREDENTIAL".equals(code)
                    || "ERROR_CAPTCHA_CHECK_FAILED".equals(code)) {
                return "Firebase could not verify this app. Add its SHA-1 and SHA-256 fingerprints, check API-key restrictions, and try on a device with Google Play services.";
            }
            return addFirebaseDetail("Phone OTP failed (" + code + ").", exception);
        }
        if (exception instanceof FirebaseApiNotAvailableException) {
            return "Google Play services cannot verify this device. Update Google Play services and try again.";
        }
        String errorType = exception.getClass().getSimpleName();
        if (errorType.contains("TooManyRequests")) {
            return "Firebase rate-limited phone OTP. Check SMS quota/billing or use a Firebase test phone number.";
        }
        if (errorType.contains("MissingActivityForRecaptcha")) {
            return "Firebase app verification could not open. Update Google Play services and add this app's SHA-1 and SHA-256 in Firebase.";
        }
        return addFirebaseDetail("Firebase phone verification failed (" + errorType + ").", exception);
    }

    private String addFirebaseDetail(String summary, Exception exception) {
        String detail = exception == null ? null : exception.getMessage();
        if (detail == null || detail.trim().isEmpty() || detail.equals(summary)) return summary;
        return summary + "\nDetails: " + detail.trim();
    }

    private String phoneCredentialError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "No internet connection. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_VERIFICATION_CODE".equals(code)) {
                return "That code is incorrect. Check the SMS and try again.";
            }
            if ("ERROR_SESSION_EXPIRED".equals(code) || "ERROR_INVALID_VERIFICATION_ID".equals(code)) {
                return "That code expired. Request a new phone OTP and try again.";
            }
            return "Phone verification failed (" + code + "). Check the code and try again.";
        }
        return "Phone code verification failed (" + exception.getClass().getSimpleName() + "). Request a new code and check Firebase Phone settings.";
    }

    private void showCodeEntry() {
        layoutVerificationCode.setVisibility(View.VISIBLE);
        editTextVerificationCode.setVisibility(View.VISIBLE);
        buttonVerifyCode.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_VERIFICATION_ID, verificationId);
        super.onSaveInstanceState(outState);
    }
}
