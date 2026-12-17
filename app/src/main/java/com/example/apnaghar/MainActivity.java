package com.example.apnaghar;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import android.os.Bundle;
import android.os.Build;
import android.content.pm.PackageManager;
import android.Manifest;
import android.view.MenuItem;
import android.widget.Toast;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.badge.BadgeDrawable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_PROFILE = "open_profile_tab";
    public static final String EXTRA_OPEN_MY_PROPERTIES = "open_my_properties_tab";

    private BottomNavigationView bottomNavigationView;
    private FirebaseAuth mAuth;
    private ListenerRegistration contactRequestListener;
    private int lastPendingRequestCount = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null) {
            startActivity(new android.content.Intent(this, LoginActivity.class));
            finish();
            return;
        }

        bottomNavigationView = findViewById(R.id.bottom_navigation_view);

        bottomNavigationView.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.nav_home) {
                    replaceFragment(new HomeFragment());
                    return true;
                } else if (item.getItemId() == R.id.nav_favorites) {
                    replaceFragment(new FavoritesFragment());
                    return true;
                } else if (item.getItemId() == R.id.nav_my_properties) {
                    replaceFragment(new MyPropertiesFragment());
                    return true;
                } else if (item.getItemId() == R.id.nav_add_property) {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user == null || user.getPhoneNumber() == null || user.getPhoneNumber().trim().isEmpty()) {
                        Toast.makeText(MainActivity.this,
                                "Verify your phone from Profile before publishing a property.", Toast.LENGTH_LONG).show();
                        bottomNavigationView.setSelectedItemId(R.id.nav_profile);
                    } else {
                        startActivity(new android.content.Intent(MainActivity.this, AddPropertyActivity.class));
                    }
                    return false;
                } else if (item.getItemId() == R.id.nav_profile) {
                    replaceFragment(new ProfileFragment());
                    return true;
                }
                return false;
            }
        });

        if (savedInstanceState == null) {
            selectRequestedTab(getIntent());
        }
        registerForPushNotifications();
        observeContactRequests();
    }

    private void selectRequestedTab(android.content.Intent intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_PROFILE, false)) {
            bottomNavigationView.setSelectedItemId(R.id.nav_profile);
        } else if (intent.getBooleanExtra(EXTRA_OPEN_MY_PROPERTIES, false)) {
            bottomNavigationView.setSelectedItemId(R.id.nav_my_properties);
        } else {
            bottomNavigationView.setSelectedItemId(R.id.nav_home);
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (bottomNavigationView != null) selectRequestedTab(intent);
    }

    private void registerForPushNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2417);
        }
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
            if (token == null || token.isEmpty()) return;
            Map<String, Object> tokenUpdate = new HashMap<>();
            tokenUpdate.put("fcmTokens", FieldValue.arrayUnion(token));
            FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                    .set(tokenUpdate, SetOptions.merge());
        });
    }

    private void observeContactRequests() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;
        contactRequestListener = FirebaseFirestore.getInstance().collection("contact_requests")
                .whereEqualTo("propertyOwnerId", user.getUid())
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null || bottomNavigationView == null) return;
                    int count = snapshot.size();
                    BadgeDrawable badge = bottomNavigationView.getOrCreateBadge(R.id.nav_my_properties);
                    badge.setVisible(count > 0);
                    if (count > 0) badge.setNumber(count);
                    else bottomNavigationView.removeBadge(R.id.nav_my_properties);
                    if (lastPendingRequestCount >= 0 && count > lastPendingRequestCount) {
                        Toast.makeText(this, "New property contact request. Check My Homes.", Toast.LENGTH_LONG).show();
                    }
                    lastPendingRequestCount = count;
                });
    }

    @Override
    protected void onDestroy() {
        if (contactRequestListener != null) contactRequestListener.remove();
        super.onDestroy();
    }

    private void replaceFragment(Fragment fragment) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        transaction.replace(R.id.fragments_container, fragment);
        transaction.commit();
    }
}
