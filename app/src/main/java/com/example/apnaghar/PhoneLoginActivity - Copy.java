package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.android.gms.tasks.Task;

import java.util.concurrent.TimeUnit;

public class PhoneLoginActivity extends AppCompatActivity {

    private static final String STATE_VERIFICATION_ID = "verification_id";
    private View layoutVerificationCode;
    private EditText editTextPhone;
    private EditText editTextVerificationCode;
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
        editTextPhone = findViewById(R.id.editTextPhone);
        editTextVerificationCode = findViewById(R.id.editTextVerificationCode);
        layoutVerificationCode = findViewById(R.id.layoutVerificationCode);
        buttonSendCode = findViewById(R.id.buttonSendCode);
        buttonVerifyCode = findViewById(R.id.buttonVerifyCode);

        callbacks = new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            @Override
            public void onVerificationCompleted(PhoneAuthCredential credential) {
                signInWithCredential(credential);
            }

            @Override
            public void onVerificationFailed(FirebaseException exception) {
                buttonSendCode.setEnabled(true);
                buttonSendCode.setText("Send code");
                String message = phoneVerificationError(exception);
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
        signInWithCredential(PhoneAuthProvider.getCredential(verificationId, code));
    }

    private void signInWithCredential(AuthCredential credential) {
        buttonSendCode.setEnabled(false);
        buttonVerifyCode.setEnabled(false);
        auth.signInWithCredential(credential).addOnCompleteListener(this, (Task<AuthResult> task) -> {
            if (task.isSuccessful()) {
                startActivity(new Intent(this, MainActivity.class));
                finish();
            } else {
                buttonSendCode.setEnabled(true);
                buttonVerifyCode.setEnabled(true);
                buttonVerifyCode.setText("Verify code");
                String message = phoneCredentialError(task.getException());
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String phoneVerificationError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "No internet connection. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_PHONE_NUMBER".equals(code)) {
                return "Enter a valid phone number with country code, for example +91 9876543210.";
            }
            if ("ERROR_APP_NOT_AUTHORIZED".equals(code)) {
                return "Phone OTP setup error: add this app's SHA-256 fingerprint in Firebase Project Settings.";
            }
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Phone sign-in is disabled. Enable the Phone provider in Firebase Authentication.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code) || "ERROR_QUOTA_EXCEEDED".equals(code)) {
                return "Firebase temporarily limited SMS requests. Wait and try again, or use a Firebase test number.";
            }
            return "Phone OTP failed (" + code + "). Check the Firebase Phone provider and app verification settings.";
        }
        return "Could not send the code. Check your connection, phone number, and Firebase Phone settings.";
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
        return "That code could not be verified. Request a new code and try again.";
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
