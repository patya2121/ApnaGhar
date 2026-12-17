package com.example.apnaghar;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class MyPropertiesFragment extends Fragment {
    private FirebaseFirestore firestore;
    private RecyclerView recyclerView;
    private TextView statusText;
    private Button contactRequestsButton;
    private MyPropertyAdapter adapter;
    private ListenerRegistration requestsListener;
    private final List<DocumentSnapshot> pendingRequests = new ArrayList<>();

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_my_properties, container, false);
        UiMotion.enter(view.findViewById(R.id.textMyPropertiesStatus), 60);
        UiMotion.enter(view.findViewById(R.id.recyclerMyProperties), 100);
        firestore = FirebaseFirestore.getInstance();
        recyclerView = view.findViewById(R.id.recyclerMyProperties);
        statusText = view.findViewById(R.id.textMyPropertiesStatus);
        contactRequestsButton = view.findViewById(R.id.buttonContactRequests);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyPropertyAdapter(new ArrayList<>(), this::editProperty, this::confirmDelete);
        recyclerView.setAdapter(adapter);
        contactRequestsButton.setOnClickListener(v -> showPendingRequests());
        loadProperties();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && firestore != null) {
            loadProperties();
            listenForContactRequests();
        }
    }

    @Override
    public void onStop() {
        if (requestsListener != null) {
            requestsListener.remove();
            requestsListener = null;
        }
        super.onStop();
    }

    private void listenForContactRequests() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || firestore == null) return;
        if (requestsListener != null) requestsListener.remove();
        requestsListener = firestore.collection("contact_requests")
                .whereEqualTo("propertyOwnerId", user.getUid())
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snapshot, error) -> {
                    if (!isAdded()) return;
                    if (error != null || snapshot == null) {
                        contactRequestsButton.setVisibility(View.GONE);
                        return;
                    }
                    pendingRequests.clear();
                    pendingRequests.addAll(snapshot.getDocuments());
                    contactRequestsButton.setVisibility(pendingRequests.isEmpty() ? View.GONE : View.VISIBLE);
                    contactRequestsButton.setText("Contact requests (" + pendingRequests.size() + ") · Review");
                });
    }

    private void showPendingRequests() {
        if (pendingRequests.isEmpty()) return;
        String[] labels = new String[pendingRequests.size()];
        for (int i = 0; i < pendingRequests.size(); i++) {
            DocumentSnapshot request = pendingRequests.get(i);
            String name = request.getString("explorerName");
            String title = request.getString("propertyTitle");
            labels[i] = (name == null || name.trim().isEmpty() ? "An explorer" : name)
                    + " · " + (title == null ? "your property" : title);
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Property contact requests")
                .setItems(labels, (dialog, which) -> showRequestDecision(pendingRequests.get(which)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showRequestDecision(DocumentSnapshot request) {
        String explorer = request.getString("explorerName");
        String propertyTitle = request.getString("propertyTitle");
        new AlertDialog.Builder(requireContext())
                .setTitle("Share your contact details?")
                .setMessage((explorer == null ? "An explorer" : explorer) + " wants to contact you about “"
                        + (propertyTitle == null ? "your property" : propertyTitle)
                        + "”. Approving shares your name, email, and mobile number with this explorer.")
                .setNeutralButton("Later", null)
                .setNegativeButton("Decline", (dialog, which) -> declineRequest(request))
                .setPositiveButton("Approve", (dialog, which) -> approveRequest(request))
                .show();
    }

    private void declineRequest(DocumentSnapshot request) {
        request.getReference().update("status", "declined", "respondedAt", System.currentTimeMillis())
                .addOnFailureListener(error -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Could not decline this request. Try again.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void approveRequest(DocumentSnapshot request) {
        FirebaseUser owner = FirebaseAuth.getInstance().getCurrentUser();
        if (owner == null || !owner.getUid().equals(request.getString("propertyOwnerId"))) return;
        firestore.collection("users").document(owner.getUid()).get()
                .addOnSuccessListener(profile -> {
                    if (!isAdded()) return;
                    String name = profile.getString("name");
                    if (name == null || name.trim().isEmpty()) name = owner.getDisplayName();
                    String email = profile.getString("email");
                    if (email == null || email.trim().isEmpty()) email = owner.getEmail();
                    // Use Firebase's verified phone claim, not a number the user merely typed into the profile.
                    String phone = owner.getPhoneNumber();

                    Map<String, Object> sharedContact = new HashMap<>();
                    sharedContact.put("ownerId", owner.getUid());
                    sharedContact.put("explorerId", request.getString("explorerId"));
                    sharedContact.put("propertyId", request.getString("propertyId"));
                    sharedContact.put("name", name == null ? "" : name);
                    sharedContact.put("email", email == null ? "" : email);
                    sharedContact.put("mobile", phone == null ? "" : phone);
                    sharedContact.put("sharedAt", System.currentTimeMillis());

                    WriteBatch batch = firestore.batch();
                    batch.update(request.getReference(), "status", "approved",
                            "respondedAt", System.currentTimeMillis());
                    batch.set(firestore.collection("users").document(owner.getUid())
                            .collection("contact_shares").document(request.getId()), sharedContact);
                    batch.commit().addOnSuccessListener(unused -> {
                        if (isAdded()) Toast.makeText(requireContext(),
                                "Contact details shared with the explorer.", Toast.LENGTH_LONG).show();
                    }).addOnFailureListener(error -> {
                        if (isAdded()) Toast.makeText(requireContext(),
                                "Could not approve this request. Check that the latest Firestore rules are published.",
                                Toast.LENGTH_LONG).show();
                    });
                })
                .addOnFailureListener(error -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Could not load your profile details.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadProperties() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            statusText.setText("Sign in to manage your properties.");
            adapter.update(new ArrayList<>());
            return;
        }
        statusText.setText("Loading your properties…");
        firestore.collection("properties").whereEqualTo("ownerId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;
                    List<Property> properties = new ArrayList<>();
                    snapshot.getDocuments().forEach(document -> properties.add(Property.fromSnapshot(document)));
                    properties.sort(Comparator.comparingLong(MyPropertiesFragment::createdAt).reversed());
                    adapter.update(properties);
                    statusText.setText(properties.isEmpty()
                            ? "You have not added any properties yet. Use Add to list your first home."
                            : properties.size() + (properties.size() == 1 ? " property listed" : " properties listed"));
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;
                    statusText.setText("Could not load your properties. Check your connection and try again.");
                });
    }

    private static long createdAt(Property property) {
        return property.getCreatedAt();
    }

    private void editProperty(Property property) {
        Intent intent = new Intent(requireContext(), EditPropertyActivity.class);
        intent.putExtra(EditPropertyActivity.EXTRA_PROPERTY_ID, property.getId());
        startActivity(intent);
    }

    private void confirmDelete(Property property) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete property?")
                .setMessage("“" + property.getTitle() + "” will be removed from listings. This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteProperty(property))
                .show();
    }

    private void deleteProperty(Property property) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || property.getId() == null) return;
        firestore.collection("properties").document(property.getId()).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists() || !user.getUid().equals(document.getString("ownerId"))) {
                        Toast.makeText(requireContext(), "You can only delete your own property.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    document.getReference().delete()
                            .addOnSuccessListener(unused -> {
                                if (isAdded()) {
                                    Toast.makeText(requireContext(), "Property deleted.", Toast.LENGTH_SHORT).show();
                                    loadProperties();
                                }
                            })
                            .addOnFailureListener(error -> {
                                if (isAdded()) {
                                    String message = error instanceof FirebaseFirestoreException
                                            && ((FirebaseFirestoreException) error).getCode()
                                            == FirebaseFirestoreException.Code.PERMISSION_DENIED
                                            ? "Firebase blocked deletion. Publish the project's firestore.rules, then try again."
                                            : "Could not delete property: " + error.getLocalizedMessage();
                                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .addOnFailureListener(error -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Could not verify property ownership.", Toast.LENGTH_LONG).show();
                });
    }
}
