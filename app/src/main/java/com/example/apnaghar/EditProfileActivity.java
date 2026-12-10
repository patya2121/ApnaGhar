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

public class EditProfileActivity extends AppCompatActivity {

    private EditText editTextName;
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
        textViewPhoneInfo = findViewById(R.id.textViewPhoneInfo);
        buttonSaveProfile = findViewById(R.id.buttonSaveProfile);
        if (!TextUtils.isEmpty(currentUser.getDisplayName())) {
            editTextName.setText(currentUser.getDisplayName());
        }
        String phone = currentUser.getPhoneNumber();
        if (TextUtils.isEmpty(phone)) {
            textViewPhoneInfo.setText("Phone number changes require verification.");
        } else {
            textViewPhoneInfo.setText("Phone: " + phone + "\nPhone number changes require verification.");
        }
        buttonSaveProfile.setOnClickListener(v -> saveProfile());
    }

    private void saveProfile() {
        String name = editTextName.getText().toString().trim();
        if (name.length() < 2 || name.length() > 60) {
            editTextName.setError("Enter a name between 2 and 60 characters");
            editTextName.requestFocus();
            return;
        }

        buttonSaveProfile.setEnabled(false);
        buttonSaveProfile.setText("Saving…");
        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();
        currentUser.updateProfile(profileUpdates).addOnCompleteListener(this, task -> {
            buttonSaveProfile.setEnabled(true);
            buttonSaveProfile.setText("Save changes");
            if (task.isSuccessful()) {
                Toast.makeText(this, "Profile updated.", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                Toast.makeText(this, "Could not save your profile. Try again.", Toast.LENGTH_LONG).show();
            }
        });
    }
}