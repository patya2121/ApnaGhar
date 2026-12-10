package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private EditText editTextName;
    private EditText editTextAddress;
    private TextView textViewPhoneInfo;
    private Button buttonSaveProfile;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        editTextName = findViewById(R.id.editTextName);
        editTextAddress = findViewById(R.id.editTextAddress);
        textViewPhoneInfo = findViewById(R.id.textViewPhoneInfo);
        buttonSaveProfile = findViewById(R.id.buttonSaveProfile);
        if (!TextUtils.isEmpty(currentUser.getDisplayName())) {
            editTextName.setText(currentUser.getDisplayName());
        }
        FirebaseFirestore.getInstance().collection("users").document(currentUser.getUid()).get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) editTextAddress.setText(document.getString("address"));
                });
        String phone = currentUser.getPhoneNumber();
        String email = currentUser.getEmail();
        textViewPhoneInfo.setText("Email: " + (TextUtils.isEmpty(email) ? "Not available" : email)
                + "\nMobile: " + (TextUtils.isEmpty(phone) ? "Not linked" : phone)
                + "\nEmail and mobile changes require re-verification.");
        buttonSaveProfile.setOnClickListener(v -> saveProfile());
    }

    private void saveProfile() {
        String name = editTextName.getText().toString().trim();
        if (name.length() < 2 || name.length() > 60) {
            editTextName.setError("Enter a name between 2 and 60 characters");
            editTextName.requestFocus();
            return;
        }
        String address = editTextAddress.getText().toString().trim();
        if (!address.isEmpty() && address.length() < 5) {
            editTextAddress.setError("Enter a full address or leave it blank");
            editTextAddress.requestFocus();
            return;
        }

        buttonSaveProfile.setEnabled(false);
        buttonSaveProfile.setText("Saving…");
        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();
        currentUser.updateProfile(profileUpdates).addOnCompleteListener(this, task -> {
            if (!task.isSuccessful()) {
                buttonSaveProfile.setEnabled(true);
                buttonSaveProfile.setText("Save changes");
                Toast.makeText(this, "Could not save your profile. Try again.", Toast.LENGTH_LONG).show();
                return;
            }
            Map<String, Object> profile = new HashMap<>();
            profile.put("name", name);
            profile.put("address", address);
            if (!TextUtils.isEmpty(currentUser.getEmail())) profile.put("email", currentUser.getEmail());
            if (!TextUtils.isEmpty(currentUser.getPhoneNumber())) profile.put("mobile", currentUser.getPhoneNumber());
            FirebaseFirestore.getInstance().collection("users").document(currentUser.getUid())
                    .set(profile, SetOptions.merge())
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, "Profile updated.", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(error -> {
                        buttonSaveProfile.setEnabled(true);
                        buttonSaveProfile.setText("Save changes");
                        Toast.makeText(this, "Name saved, but address could not be saved. Try again.", Toast.LENGTH_LONG).show();
                    });
        });
    }
}
