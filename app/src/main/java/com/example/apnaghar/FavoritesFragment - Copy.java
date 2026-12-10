package com.example.apnaghar;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FavoritesFragment extends Fragment {

    private RecyclerView recyclerView;
    private TextView textViewEmpty;
    private ProgressBar progressBar;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private PropertyAdapter adapter;

    public FavoritesFragment() {
        // Required empty public constructor.
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_favorites, container, false);
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        recyclerView = view.findViewById(R.id.recyclerViewFavorites);
        textViewEmpty = view.findViewById(R.id.textViewEmptyFavorites);
        progressBar = view.findViewById(R.id.progressFavorites);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PropertyAdapter(new ArrayList<>());
        adapter.setOnItemClickListener(new PropertyAdapter.OnItemClickListener() {
            @Override
            public void onFavoriteClick(Property property) {
                removeFavorite(property);
            }

            @Override
            public void onItemClick(Property property) {
                Intent intent = new Intent(requireContext(), PropertyDetailsActivity.class);
                intent.putExtra("property_id", property.getId());
                startActivity(intent);
            }
        });
        recyclerView.setAdapter(adapter);
        loadFavoriteProperties();
        return view;
    }

    private void loadFavoriteProperties() {
        if (auth.getCurrentUser() == null) {
            showEmpty("Sign in to see your saved homes.");
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        textViewEmpty.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
        String userId = auth.getCurrentUser().getUid();
        db.collection("users").document(userId).collection("favorites").get()
                .addOnSuccessListener(favorites -> {
                    if (!hasActiveView()) return;
                    List<Task<DocumentSnapshot>> propertyTasks = new ArrayList<>();
                    for (DocumentSnapshot favorite : favorites.getDocuments()) {
                        propertyTasks.add(db.collection("properties").document(favorite.getId()).get());
                    }

                    if (propertyTasks.isEmpty()) {
                        progressBar.setVisibility(View.GONE);
                        adapter.updateList(new ArrayList<>());
                        showEmpty("Your saved homes will appear here.");
                        return;
                    }

                    Tasks.whenAllSuccess(propertyTasks).addOnSuccessListener(results -> {
                        if (!hasActiveView()) return;
                        List<Property> properties = new ArrayList<>();
                        for (Object result : results) {
                            DocumentSnapshot document = (DocumentSnapshot) result;
                            if (document.exists()) properties.add(Property.fromSnapshot(document));
                        }
                        progressBar.setVisibility(View.GONE);
                        Set<String> ids = new HashSet<>();
                        for (Property property : properties) ids.add(property.getId());
                        adapter.setFavoriteIds(ids);
                        adapter.updateList(properties);
                        if (properties.isEmpty()) {
                            showEmpty("Your saved homes are no longer available.");
                        } else {
                            recyclerView.setVisibility(View.VISIBLE);
                            textViewEmpty.setVisibility(View.GONE);
                        }
                    }).addOnFailureListener(error -> {
                        if (!hasActiveView()) return;
                        showEmpty("Could not load saved homes. Check your connection and try again.");
                    });
                })
                .addOnFailureListener(error -> {
                    if (hasActiveView()) {
                        showEmpty("Could not load saved homes. Check your connection and try again.");
                    }
                });
    }

    private void removeFavorite(Property property) {
        if (auth.getCurrentUser() == null || property.getId() == null) return;
        db.collection("users").document(auth.getCurrentUser().getUid())
                .collection("favorites").document(property.getId()).delete()
                .addOnSuccessListener(unused -> {
                    if (!hasActiveView()) return;
                    Toast.makeText(requireContext(), "Removed from favorites.", Toast.LENGTH_SHORT).show();
                    loadFavoriteProperties();
                })
                .addOnFailureListener(error -> {
                    if (hasActiveView()) {
                        Toast.makeText(requireContext(), "Could not remove this home.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private boolean hasActiveView() {
        return isAdded() && getView() != null && recyclerView != null
                && textViewEmpty != null && progressBar != null && adapter != null;
    }

    private void showEmpty(String message) {
        if (textViewEmpty == null) return;
        if (progressBar != null) progressBar.setVisibility(View.GONE);
        textViewEmpty.setText(message);
        textViewEmpty.setVisibility(View.VISIBLE);
        if (recyclerView != null) recyclerView.setVisibility(View.GONE);
    }

    @Override
    public void onDestroyView() {
        recyclerView = null;
        textViewEmpty = null;
        progressBar = null;
        adapter = null;
        super.onDestroyView();
    }
}