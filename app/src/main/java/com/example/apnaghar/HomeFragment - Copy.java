package com.example.apnaghar;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.Task;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class HomeFragment extends Fragment {

    private static final String ALL_TYPES = "All";

    private RecyclerView recyclerViewCategories;
    private RecyclerView recyclerViewRecentProperties;
    private EditText searchViewProperties;
    private ProgressBar progressProperties;
    private TextView textViewEmptyProperties;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private PropertyAdapter propertyAdapter;
    private CategoryAdapter categoryAdapter;
    private final List<Property> allProperties = new ArrayList<>();
    private String locationQuery = "";
    private int selectedBedrooms;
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
        UiMotion.enter(view.findViewById(R.id.homeEyebrow), 0);
        UiMotion.enter(view.findViewById(R.id.textHomeHeadline), 35);
        UiMotion.enter(view.findViewById(R.id.searchViewProperties), 70);
        UiMotion.enter(view.findViewById(R.id.recyclerViewCategories), 110);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        recyclerViewCategories = view.findViewById(R.id.recyclerViewCategories);
        recyclerViewRecentProperties = view.findViewById(R.id.recyclerViewRecentProperties);
        searchViewProperties = view.findViewById(R.id.searchViewProperties);
        progressProperties = view.findViewById(R.id.progressProperties);
        textViewEmptyProperties = view.findViewById(R.id.textViewEmptyProperties);
        FloatingActionButton fabFilter = view.findViewById(R.id.fabFilter);

        recyclerViewCategories.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        List<Category> categories = buildCategories();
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
        UiMotion.enter(view.findViewById(R.id.recyclerViewRecentProperties), 145);

        searchViewProperties.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable text) {
                searchQuery = text == null ? "" : text.toString().trim();
                renderProperties();
            }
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
            if (categoryAdapter != null) {
                categoryAdapter.setCategories(buildCategories());
                categoryAdapter.setSelectedCategory(selectedType);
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
        EditText locationInput = dialogView.findViewById(R.id.editTextLocationFilter);
        Spinner typeSpinner = dialogView.findViewById(R.id.spinnerPropertyType);
        Spinner bedroomsSpinner = dialogView.findViewById(R.id.spinnerBedrooms);
        Button applyButton = dialogView.findViewById(R.id.buttonApply);
        Button cancelButton = dialogView.findViewById(R.id.buttonCancel);

        if (minPrice != null) minInput.setText(formatFilterPrice(minPrice));
        if (maxPrice != null) maxInput.setText(formatFilterPrice(maxPrice));
        locationInput.setText(locationQuery);

        String[] types = getAvailableTypes().toArray(new String[0]);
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

        String[] bedroomOptions = {"Any bedrooms", "1 BHK", "2 BHK", "3 BHK", "4+ BHK"};
        ArrayAdapter<String> bedroomAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, bedroomOptions);
        bedroomAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        bedroomsSpinner.setAdapter(bedroomAdapter);
        bedroomsSpinner.setSelection(selectedBedrooms >= 4 ? 4 : selectedBedrooms);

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
            locationQuery = locationInput.getText().toString().trim();
            selectedBedrooms = bedroomsSpinner.getSelectedItemPosition();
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
            String address = property.getAddress() == null ? "" : property.getAddress();
            String priceText = property.getPrice() == null ? "" : property.getPrice();
            String searchable = title + " " + type + " " + address + " " + priceText;
            if (!normalizedSearch.isEmpty()
                    && !searchable.toLowerCase(Locale.ROOT).contains(normalizedSearch)) continue;
            if (!ALL_TYPES.equalsIgnoreCase(selectedType)
                    && !selectedType.equalsIgnoreCase(type)) continue;

            if (!locationQuery.isEmpty()
                    && !address.toLowerCase(Locale.ROOT).contains(locationQuery.toLowerCase(Locale.ROOT))) continue;
            Integer bedrooms = property.getBedrooms();
            if (selectedBedrooms > 0 && (bedrooms == null
                    || (selectedBedrooms == 4 ? bedrooms < 4 : bedrooms != selectedBedrooms))) continue;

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
                    && ALL_TYPES.equalsIgnoreCase(selectedType) && minPrice == null && maxPrice == null
                    && locationQuery.isEmpty() && selectedBedrooms == 0) {
                textViewEmptyProperties.setText("No homes listed yet. Add the first property to get started.");
            } else {
                textViewEmptyProperties.setText("No homes match your search. Try changing your filters.");
            }
        }
    }

    private List<String> getAvailableTypes() {
        LinkedHashSet<String> types = new LinkedHashSet<>();
        types.add(ALL_TYPES);
        types.add("Apartment");
        types.add("House");
        types.add("Villa");
        types.add("Office");
        types.add("Plot");
        for (Property property : allProperties) {
            String type = property.getType();
            if (type != null && !type.trim().isEmpty()) types.add(type.trim());
        }
        return new ArrayList<>(types);
    }

    private List<Category> buildCategories() {
        List<Category> categories = new ArrayList<>();
        for (String type : getAvailableTypes()) {
            categories.add(new Category(type, categoryIcon(type)));
        }
        return categories;
    }

    private int categoryIcon(String type) {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if ("all".equals(normalized)) return R.drawable.ic_explore_home_24dp;
        if (normalized.contains("apartment") || normalized.contains("flat")) return R.drawable.ic_apartment_24dp;
        if (normalized.contains("villa")) return R.drawable.ic_villa_24dp;
        if (normalized.contains("office") || normalized.contains("commercial")) return R.drawable.ic_business_24dp;
        if (normalized.contains("plot") || normalized.contains("land")) return R.drawable.ic_land_24dp;
        return R.drawable.ic_home_outline_24dp;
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
