package com.example.apnaghar;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.SearchView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.Task;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class HomeFragment extends Fragment {

    private static final String ALL_TYPES = "All";

    private RecyclerView recyclerViewCategories;
    private RecyclerView recyclerViewRecentProperties;
    private SearchView searchViewProperties;
    private ProgressBar progressProperties;
    private TextView textViewEmptyProperties;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private PropertyAdapter propertyAdapter;
    private CategoryAdapter categoryAdapter;
    private final List<Property> allProperties = new ArrayList<>();
    private ListenerRegistration propertiesListener;
    private String searchQuery = "";
    private String selectedType = ALL_TYPES;
    private Double minPrice;
    private Double maxPrice;
    private boolean loadFailed;

    public HomeFragment() {
        // Required empty public constructor.
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        recyclerViewCategories = view.findViewById(R.id.recyclerViewCategories);
        recyclerViewRecentProperties = view.findViewById(R.id.recyclerViewRecentProperties);
        searchViewProperties = view.findViewById(R.id.searchViewProperties);
        progressProperties = view.findViewById(R.id.progressProperties);
        textViewEmptyProperties = view.findViewById(R.id.textViewEmptyProperties);
        Button buttonAddProperty = view.findViewById(R.id.buttonAddProperty);
        FloatingActionButton fabFilter = view.findViewById(R.id.fabFilter);

        recyclerViewCategories.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        List<Category> categories = new ArrayList<>();
        categories.add(new Category(ALL_TYPES, R.drawable.ic_home_black_24dp));
        categories.add(new Category("Apartment", R.drawable.ic_home_black_24dp));
        categories.add(new Category("House", R.drawable.ic_home_black_24dp));
        categories.add(new Category("Villa", R.drawable.ic_home_black_24dp));
        categories.add(new Category("Office", R.drawable.ic_home_black_24dp));
        categoryAdapter = new CategoryAdapter(categories);
        categoryAdapter.setOnCategoryClickListener(category -> {
            selectedType = category.getName();
            renderProperties();
        });
        recyclerViewCategories.setAdapter(categoryAdapter);

        recyclerViewRecentProperties.setLayoutManager(new LinearLayoutManager(requireContext()));
        propertyAdapter = new PropertyAdapter(new ArrayList<>());
        propertyAdapter.setOnItemClickListener(new PropertyAdapter.OnItemClickListener() {
            @Override
            public void onFavoriteClick(Property property) {
                toggleFavorite(property);
            }

            @Override
            public void onItemClick(Property property) {
                Intent intent = new Intent(requireContext(), PropertyDetailsActivity.class);
                intent.putExtra("property_id", property.getId());
                startActivity(intent);
            }
        });
        recyclerViewRecentProperties.setAdapter(propertyAdapter);

        searchViewProperties.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchQuery = query == null ? "" : query.trim();
                renderProperties();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                searchQuery = newText == null ? "" : newText.trim();
                renderProperties();
                return true;
            }
        });

        buttonAddProperty.setOnClickListener(v -> {
            com.google.firebase.auth.FirebaseUser user = auth.getCurrentUser();
            if (user == null || TextUtils.isEmpty(user.getPhoneNumber())) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Verify your phone to publish")
                        .setMessage("You can browse all properties now. Verify your mobile number in Profile before publishing a property.")
                        .setNegativeButton("Not now", null)
                        .setPositiveButton("Go to Profile", (dialog, which) -> {
                            BottomNavigationView navigation = requireActivity().findViewById(R.id.bottom_navigation_view);
                            if (navigation != null) navigation.setSelectedItemId(R.id.nav_profile);
                        })
                        .show();
                return;
            }
            startActivity(new Intent(requireContext(), AddPropertyActivity.class));
        });
        fabFilter.setOnClickListener(v -> showFilterDialog());

        renderProperties();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (db == null) return;

        if (progressProperties != null) progressProperties.setVisibility(View.VISIBLE);
        if (textViewEmptyProperties != null) textViewEmptyProperties.setVisibility(View.GONE);
        if (recyclerViewRecentProperties != null) recyclerViewRecentProperties.setVisibility(View.VISIBLE);
        propertiesListener = db.collection("properties").addSnapshotListener((snapshot, error) -> {
            if (!isAdded() || getView() == null) return;
            if (error != null || snapshot == null) {
                loadFailed = true;
                if (progressProperties != null) progressProperties.setVisibility(View.GONE);
                renderProperties();
                return;
            }

            loadFailed = false;
            allProperties.clear();
            for (DocumentSnapshot document : snapshot.getDocuments()) {
                allProperties.add(Property.fromSnapshot(document));
            }
            if (progressProperties != null) progressProperties.setVisibility(View.GONE);
            renderProperties();
        });

        if (auth.getCurrentUser() != null) {
            db.collection("users").document(auth.getCurrentUser().getUid()).collection("favorites").get()
                    .addOnSuccessListener(favorites -> {
                        if (!isAdded() || propertyAdapter == null) return;
                        Set<String> ids = new HashSet<>();
                        for (DocumentSnapshot favorite : favorites.getDocuments()) ids.add(favorite.getId());
                        propertyAdapter.setFavoriteIds(ids);
                    });
        }
    }

    @Override
    public void onStop() {
        if (propertiesListener != null) {
            propertiesListener.remove();
            propertiesListener = null;
        }
        super.onStop();
    }
    @Override
    public void onDestroyView() {
        recyclerViewCategories = null;
        recyclerViewRecentProperties = null;
        searchViewProperties = null;
        progressProperties = null;
        textViewEmptyProperties = null;
        propertyAdapter = null;
        categoryAdapter = null;
        super.onDestroyView();
    }

    private void showFilterDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_filter_properties, null);
        EditText minInput = dialogView.findViewById(R.id.editTextMinPrice);
        EditText maxInput = dialogView.findViewById(R.id.editTextMaxPrice);
        Spinner typeSpinner = dialogView.findViewById(R.id.spinnerPropertyType);
        Button applyButton = dialogView.findViewById(R.id.buttonApply);
        Button cancelButton = dialogView.findViewById(R.id.buttonCancel);

        if (minPrice != null) minInput.setText(formatFilterPrice(minPrice));
        if (maxPrice != null) maxInput.setText(formatFilterPrice(maxPrice));

        String[] types = {ALL_TYPES, "Apartment", "House", "Villa", "Office"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, types);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(spinnerAdapter);
        for (int i = 0; i < types.length; i++) {
            if (types[i].equalsIgnoreCase(selectedType)) {
                typeSpinner.setSelection(i);
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(dialogView).create();
        applyButton.setOnClickListener(v -> {
            Double min = readOptionalPrice(minInput);
            Double max = readOptionalPrice(maxInput);
            if (!TextUtils.isEmpty(minInput.getText()) && min == null) {
                minInput.setError("Enter a valid price");
                return;
            }
            if (!TextUtils.isEmpty(maxInput.getText()) && max == null) {
                maxInput.setError("Enter a valid price");
                return;
            }
            if (min != null && max != null && min > max) {
                maxInput.setError("Maximum must be at least the minimum");
                return;
            }

            minPrice = min;
            maxPrice = max;
            selectedType = String.valueOf(typeSpinner.getSelectedItem());
            if (categoryAdapter != null) categoryAdapter.setSelectedCategory(selectedType);
            renderProperties();
            dialog.dismiss();
        });
        cancelButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private Double readOptionalPrice(EditText input) {
        String value = input.getText().toString().trim();
        if (value.isEmpty()) return null;
        try {
            double price = Double.parseDouble(value);
            return Double.isFinite(price) && price >= 0 ? price : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String formatFilterPrice(Double price) {
        return price == Math.rint(price) ? String.valueOf(price.longValue()) : String.valueOf(price);
    }

    private void renderProperties() {
        if (propertyAdapter == null || recyclerViewRecentProperties == null
                || textViewEmptyProperties == null) return;

        List<Property> visibleProperties = new ArrayList<>();
        String normalizedSearch = searchQuery.toLowerCase(Locale.ROOT);
        for (Property property : allProperties) {
            String title = property.getTitle() == null ? "" : property.getTitle();
            String type = property.getType() == null ? "" : property.getType();
            if (!normalizedSearch.isEmpty()
                    && !title.toLowerCase(Locale.ROOT).contains(normalizedSearch)) continue;
            if (!ALL_TYPES.equalsIgnoreCase(selectedType)
                    && !selectedType.equalsIgnoreCase(type)) continue;

            Double price = parsePrice(property.getPrice());
            if (minPrice != null && (price == null || price < minPrice)) continue;
            if (maxPrice != null && (price == null || price > maxPrice)) continue;
            visibleProperties.add(property);
        }

        propertyAdapter.updateList(visibleProperties);
        boolean empty = visibleProperties.isEmpty();
        recyclerViewRecentProperties.setVisibility(empty ? View.GONE : View.VISIBLE);
        textViewEmptyProperties.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            if (loadFailed) {
                textViewEmptyProperties.setText("Could not load homes. Check your connection and try again.");
            } else if (allProperties.isEmpty() && searchQuery.isEmpty()
                    && ALL_TYPES.equalsIgnoreCase(selectedType) && minPrice == null && maxPrice == null) {
                textViewEmptyProperties.setText("No homes listed yet. Add the first property to get started.");
            } else {
                textViewEmptyProperties.setText("No homes match your search. Try changing your filters.");
            }
        }
    }

    private Double parsePrice(String value) {
        if (value == null) return null;
        String normalized = value.replaceAll("[,\\s₹]", "");
        if (normalized.isEmpty()) return null;
        try {
            double price = Double.parseDouble(normalized);
            return Double.isFinite(price) && price >= 0 ? price : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void toggleFavorite(Property property) {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(requireContext(), "Sign in to save homes.", Toast.LENGTH_SHORT).show();
            return;
        }
        String propertyId = property.getId();
        if (TextUtils.isEmpty(propertyId)) {
            Toast.makeText(requireContext(), "This home could not be saved.", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean wasFavorite = propertyAdapter != null && propertyAdapter.isFavorite(propertyId);
        com.google.firebase.firestore.DocumentReference favoriteRef = db.collection("users")
                .document(auth.getCurrentUser().getUid()).collection("favorites").document(propertyId);
        Task<Void> updateTask;
        if (wasFavorite) {
            updateTask = favoriteRef.delete();
        } else {
            Map<String, Object> favorite = new HashMap<>();
            favorite.put("propertyId", propertyId);
            updateTask = favoriteRef.set(favorite);
        }
        updateTask.addOnSuccessListener(unused -> {
            if (!isAdded() || propertyAdapter == null) return;
            propertyAdapter.setFavorite(propertyId, !wasFavorite);
            Toast.makeText(requireContext(), wasFavorite ? "Removed from favorites." : "Saved to favorites.",
                    Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(error -> {
            if (isAdded()) Toast.makeText(requireContext(), "Could not update favorites. Try again.",
                    Toast.LENGTH_SHORT).show();
        });
    }
}
