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
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileFragment extends Fragment {

    private TextView textViewUserName;
    private TextView textViewUserEmail;
    private TextView textViewUserPhone;
    private TextView textViewUserAddress;
    private Button buttonSignOut;
    private Button buttonEditProfile;
    private FirebaseAuth auth;

    public ProfileFragment() {
        // Required empty public constructor.
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        UiMotion.enter(view.findViewById(R.id.profileIcon), 0);
        UiMotion.enter(view.findViewById(R.id.textViewUserName), 60);
        UiMotion.enter(view.findViewById(R.id.buttonEditProfile), 110);
        auth = FirebaseAuth.getInstance();
        textViewUserName = view.findViewById(R.id.textViewUserName);
        textViewUserEmail = view.findViewById(R.id.textViewUserEmail);
        textViewUserPhone = view.findViewById(R.id.textViewUserPhone);
        textViewUserAddress = view.findViewById(R.id.textViewUserAddress);
        buttonSignOut = view.findViewById(R.id.buttonSignOut);
        buttonEditProfile = view.findViewById(R.id.buttonEditProfile);

        loadProfile(auth.getCurrentUser());
        buttonSignOut.setOnClickListener(v -> {
            auth.signOut();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
        buttonEditProfile.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (auth != null && textViewUserName != null) loadProfile(auth.getCurrentUser());
    }

    private void loadProfile(FirebaseUser user) {
        if (user == null) {
            textViewUserName.setText("Sign in to view your profile");
            textViewUserEmail.setText("");
            textViewUserPhone.setText("");
            textViewUserAddress.setText("");
            buttonEditProfile.setEnabled(false);
            return;
        }
        buttonEditProfile.setEnabled(true);
        String name = user.getDisplayName();
        textViewUserName.setText(name == null || name.trim().isEmpty() ? "Add your name" : name.trim());
        String email = user.getEmail();
        textViewUserEmail.setText(email == null || email.trim().isEmpty()
                ? "Email not available" : email.trim());
        String phone = user.getPhoneNumber();
        textViewUserPhone.setText(phone == null || phone.trim().isEmpty()
                ? "Mobile number not available" : "Mobile: " + phone.trim());
        textViewUserAddress.setText("Address not added");
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(document -> {
                    if (!isAdded() || auth.getCurrentUser() == null
                            || !auth.getCurrentUser().getUid().equals(user.getUid())) return;
                    String savedName = document.getString("name");
                    String savedEmail = document.getString("email");
                    String savedPhone = document.getString("mobile");
                    String address = document.getString("address");
                    if (savedName != null && !savedName.trim().isEmpty()) textViewUserName.setText(savedName.trim());
                    if (savedEmail != null && !savedEmail.trim().isEmpty()) textViewUserEmail.setText(savedEmail.trim());
                    if (savedPhone != null && !savedPhone.trim().isEmpty()) textViewUserPhone.setText("Mobile: " + savedPhone.trim());
                    textViewUserAddress.setText(address == null || address.trim().isEmpty()
                            ? "Address not added" : "Address: " + address.trim());
                });
    }
}
