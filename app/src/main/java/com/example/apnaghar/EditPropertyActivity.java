package com.example.apnaghar;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public class EditPropertyActivity extends AppCompatActivity {
    public static final String EXTRA_PROPERTY_ID = "property_id";

    private EditText titleInput, priceInput, typeInput, descriptionInput;
    private EditText bedroomsInput, bathroomsInput, areaInput, addressInput;
    private MaterialButton saveButton;
    private FirebaseFirestore firestore;
    private String propertyId;
    private boolean loading = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_property);
        firestore = FirebaseFirestore.getInstance();
        propertyId = getIntent().getStringExtra(EXTRA_PROPERTY_ID);
        titleInput = findViewById(R.id.editPropertyTitle);
        priceInput = findViewById(R.id.editPropertyPrice);
        typeInput = findViewById(R.id.editPropertyType);
        descriptionInput = findViewById(R.id.editPropertyDescription);
        bedroomsInput = findViewById(R.id.editPropertyBedrooms);
        bathroomsInput = findViewById(R.id.editPropertyBathrooms);
        areaInput = findViewById(R.id.editPropertyArea);
        addressInput = findViewById(R.id.editPropertyAddress);
        saveButton = findViewById(R.id.buttonSaveProperty);
        saveButton.setOnClickListener(view -> saveChanges());

        if (TextUtils.isEmpty(propertyId)) {
            Toast.makeText(this, "Property not found.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        loadProperty();
    }

    private void loadProperty() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { finish(); return; }
        saveButton.setEnabled(false);
        firestore.collection("properties").document(propertyId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists() || !user.getUid().equals(document.getString("ownerId"))) {
                        Toast.makeText(this, "You can only edit your own property.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    fillFields(document);
                    loading = false;
                    saveButton.setEnabled(true);
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(this, "Could not load property details.", Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void fillFields(DocumentSnapshot document) {
        titleInput.setText(document.getString("title"));
        priceInput.setText(String.valueOf(document.get("price") == null ? "" : document.get("price")));
        typeInput.setText(document.getString("type"));
        descriptionInput.setText(document.getString("description"));
        bedroomsInput.setText(String.valueOf(document.get("bedrooms") == null ? "" : document.get("bedrooms")));
        bathroomsInput.setText(String.valueOf(document.get("bathrooms") == null ? "" : document.get("bathrooms")));
        areaInput.setText(document.getString("area"));
        addressInput.setText(document.getString("address"));
    }

    private void saveChanges() {
        if (loading) return;
        String title = titleInput.getText().toString().trim();
        String priceText = priceInput.getText().toString().trim().replaceAll("[,\\s₹]", "");
        String type = typeInput.getText().toString().trim();
        if (title.length() < 3 || title.length() > 80) {
            titleInput.setError("Enter a title between 3 and 80 characters");
            titleInput.requestFocus();
            return;
        }
        BigDecimal price;
        try {
            price = new BigDecimal(priceText);
            if (price.signum() <= 0) throw new NumberFormatException();
        } catch (Exception error) {
            priceInput.setError("Enter a valid price greater than zero");
            priceInput.requestFocus();
            return;
        }
        if (type.isEmpty() || type.length() > 40) {
            typeInput.setError("Enter a property type");
            typeInput.requestFocus();
            return;
        }
        if (addressInput.getText().toString().trim().length() < 5) {
            addressInput.setError("Enter the property address");
            addressInput.requestFocus();
            return;
        }

        Map<String, Object> changes = new HashMap<>();
        changes.put("title", title);
        changes.put("price", price.stripTrailingZeros().toPlainString());
        changes.put("type", type);
        changes.put("description", descriptionInput.getText().toString().trim());
        changes.put("bedrooms", parseOptionalInteger(bedroomsInput.getText().toString()));
        changes.put("bathrooms", parseOptionalInteger(bathroomsInput.getText().toString()));
        changes.put("area", areaInput.getText().toString().trim());
        changes.put("address", addressInput.getText().toString().trim());

        saveButton.setEnabled(false);
        saveButton.setText("Saving…");
        firestore.collection("properties").document(propertyId).update(changes)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Property updated.", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(error -> {
                    saveButton.setEnabled(true);
                    saveButton.setText("Save changes");
                    Toast.makeText(this, "Could not save changes. Please try again.", Toast.LENGTH_LONG).show();
                });
    }

    private Integer parseOptionalInteger(String text) {
        try { return text.trim().isEmpty() ? null : Integer.parseInt(text.trim()); }
        catch (NumberFormatException ignored) { return null; }
    }
}
