package com.example.apnaghar;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MyPropertiesFragment extends Fragment {
    private FirebaseFirestore firestore;
    private RecyclerView recyclerView;
    private TextView statusText;
    private MyPropertyAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_my_properties, container, false);
        UiMotion.enter(view.findViewById(R.id.textMyPropertiesStatus), 60);
        UiMotion.enter(view.findViewById(R.id.recyclerMyProperties), 100);
        firestore = FirebaseFirestore.getInstance();
        recyclerView = view.findViewById(R.id.recyclerMyProperties);
        statusText = view.findViewById(R.id.textMyPropertiesStatus);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyPropertyAdapter(new ArrayList<>(), this::editProperty, this::confirmDelete);
        recyclerView.setAdapter(adapter);
        loadProperties();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && firestore != null) loadProperties();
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
