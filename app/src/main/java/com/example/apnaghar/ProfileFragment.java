package com.example.apnaghar;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileFragment extends Fragment {

    private TextView textViewUserName;
    private TextView textViewUserEmail;
    private TextView textViewPhoneStatus;
    private Button buttonSignOut;
    private Button buttonEditProfile;
    private Button buttonVerifyPhone;
    private FirebaseAuth auth;

    public ProfileFragment() {
        // Required empty public constructor.
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        auth = FirebaseAuth.getInstance();
        textViewUserName = view.findViewById(R.id.textViewUserName);
        textViewUserEmail = view.findViewById(R.id.textViewUserEmail);
        textViewPhoneStatus = view.findViewById(R.id.textViewPhoneStatus);
        buttonSignOut = view.findViewById(R.id.buttonSignOut);
        buttonEditProfile = view.findViewById(R.id.buttonEditProfile);
        buttonVerifyPhone = view.findViewById(R.id.buttonVerifyPhone);

        updateUI(auth.getCurrentUser());
        buttonSignOut.setOnClickListener(v -> {
            auth.signOut();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
        buttonEditProfile.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        buttonVerifyPhone.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), PhoneLoginActivity.class);
            intent.putExtra(PhoneLoginActivity.EXTRA_LINK_PHONE_TO_CURRENT_USER, true);
            startActivity(intent);
        });
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (auth != null && textViewUserName != null) updateUI(auth.getCurrentUser());
    }

    private void updateUI(FirebaseUser user) {
        if (user == null) {
            textViewUserName.setText("Sign in to view your profile");
            textViewUserEmail.setText("");
            buttonEditProfile.setEnabled(false);
            textViewPhoneStatus.setText("Sign in to verify a phone number.");
            buttonVerifyPhone.setVisibility(View.GONE);
            return;
        }
        String name = user.getDisplayName();
        textViewUserName.setText(name == null || name.trim().isEmpty() ? "Add your name" : name.trim());
        String email = user.getEmail();
        textViewUserEmail.setText(email == null || email.trim().isEmpty()
                ? "Email not available" : email.trim());
        String phone = user.getPhoneNumber();
        boolean verified = phone != null && !phone.trim().isEmpty();
        textViewPhoneStatus.setText(verified ? "Verified phone: " + phone
                : "Phone not verified. You can browse properties, but must verify your phone to publish.");
        buttonVerifyPhone.setVisibility(verified ? View.GONE : View.VISIBLE);
        buttonVerifyPhone.setText("Verify phone number");
    }
}
