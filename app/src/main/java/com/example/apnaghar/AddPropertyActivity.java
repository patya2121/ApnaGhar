package com.example.apnaghar;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AddPropertyActivity extends AppCompatActivity {

    private static final String STATE_PENDING_PROPERTY_ID = "pending_property_id";

    private EditText titleInput, priceInput, descriptionInput, bedroomsInput, bathroomsInput;
    private EditText areaInput, addressInput, customTypeInput;
    private TextInputLayout customTypeLayout;
    private Spinner typeSpinner;
    private MaterialButton publishButton, propertyPhotosButton, roomPhotosButton, locationButton;
    private LinearLayout propertyPhotoPreview, roomPhotoList;
    private TextView coordinatesText;
    private LatLng selectedLocation;
    private final List<Uri> propertyPhotos = new ArrayList<>();
    private final Map<String, List<Uri>> roomPhotos = new LinkedHashMap<>();
    private String pendingRoomName;
    private String pendingPropertyId;
    private boolean publishing;
    private FirebaseFirestore db;

    private final ActivityResultLauncher<Intent> locationPicker =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Intent data = result.getData();
                if (!data.hasExtra(MapLocationPickerActivity.EXTRA_LATITUDE)
                        || !data.hasExtra(MapLocationPickerActivity.EXTRA_LONGITUDE)) return;
                double latitude = data.getDoubleExtra(MapLocationPickerActivity.EXTRA_LATITUDE, 0);
                double longitude = data.getDoubleExtra(MapLocationPickerActivity.EXTRA_LONGITUDE, 0);
                selectedLocation = new LatLng(latitude, longitude);
                String selectedAddress = data.getStringExtra(MapLocationPickerActivity.EXTRA_ADDRESS);
                addressInput.setText(selectedAddress == null ? "" : selectedAddress);
                coordinatesText.setText(String.format(Locale.getDefault(), "Selected: %.5f, %.5f",
                        latitude, longitude));
                locationButton.setText("Change selected location");
            });

    private final ActivityResultLauncher<String> propertyPhotoPicker =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null || uris.isEmpty()) return;
                for (Uri uri : uris) {
                    if (propertyPhotos.size() >= 12) break;
                    if (!propertyPhotos.contains(uri)) propertyPhotos.add(uri);
                }
                renderPropertyPhotos();
            });

    private final ActivityResultLauncher<String> roomPhotoPicker =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (pendingRoomName == null || uris == null || uris.isEmpty()) return;
                List<Uri> photos = roomPhotos.get(pendingRoomName);
                if (photos == null) photos = new ArrayList<>();
                for (Uri uri : uris) if (!photos.contains(uri)) photos.add(uri);
                roomPhotos.put(pendingRoomName, photos);
                pendingRoomName = null;
                renderRoomPhotos();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_property);
        FirebaseUser signedInUser = FirebaseAuth.getInstance().getCurrentUser();
        if (signedInUser == null || signedInUser.getPhoneNumber() == null
                || signedInUser.getPhoneNumber().trim().isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Phone verification required")
                    .setMessage("You can browse properties without verification. Verify your phone from Profile before publishing.")
                    .setNegativeButton("Go back", (dialog, which) -> finish())
                    .setPositiveButton("Go to Profile", (dialog, which) -> {
                        Intent profileIntent = new Intent(this, MainActivity.class);
                        profileIntent.putExtra(MainActivity.EXTRA_OPEN_PROFILE, true);
                        startActivity(profileIntent);
                        finish();
                    })
                    .setOnCancelListener(dialog -> finish())
                    .show();
            return;
        }
        db = FirebaseFirestore.getInstance();
        if (savedInstanceState != null) {
            pendingPropertyId = savedInstanceState.getString(STATE_PENDING_PROPERTY_ID);
        }

        titleInput = findViewById(R.id.editTextTitle);
        priceInput = findViewById(R.id.editTextPrice);
        descriptionInput = findViewById(R.id.editTextDescription);
        bedroomsInput = findViewById(R.id.editTextBedrooms);
        bathroomsInput = findViewById(R.id.editTextBathrooms);
        areaInput = findViewById(R.id.editTextArea);
        addressInput = findViewById(R.id.editTextAddress);
        typeSpinner = findViewById(R.id.spinnerPropertyType);
        customTypeInput = findViewById(R.id.editTextCustomPropertyType);
        customTypeLayout = findViewById(R.id.layoutCustomPropertyType);
        publishButton = findViewById(R.id.buttonAddProperty);
        propertyPhotosButton = findViewById(R.id.buttonChoosePropertyPhotos);
        roomPhotosButton = findViewById(R.id.buttonAddRoomPhotos);
        locationButton = findViewById(R.id.buttonSelectLocation);
        propertyPhotoPreview = findViewById(R.id.propertyPhotoPreview);
        roomPhotoList = findViewById(R.id.roomPhotoList);
        coordinatesText = findViewById(R.id.textMapCoordinates);

        String[] types = {"Apartment", "House", "Villa", "Office", "Plot", "Other (enter manually)"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, types);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(adapter);
        typeSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                boolean custom = position == types.length - 1;
                customTypeLayout.setVisibility(custom ? View.VISIBLE : View.GONE);
                if (!custom) customTypeInput.setError(null);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

        propertyPhotosButton.setOnClickListener(v -> propertyPhotoPicker.launch("image/*"));
        roomPhotosButton.setOnClickListener(v -> promptForRoomName());
        publishButton.setOnClickListener(v -> publishProperty());
        locationButton.setOnClickListener(v -> openLocationPicker());
    }

    private void openLocationPicker() {
        Intent intent = new Intent(this, MapLocationPickerActivity.class);
        if (selectedLocation != null) {
            intent.putExtra(MapLocationPickerActivity.EXTRA_LATITUDE, selectedLocation.latitude);
            intent.putExtra(MapLocationPickerActivity.EXTRA_LONGITUDE, selectedLocation.longitude);
        }
        intent.putExtra(MapLocationPickerActivity.EXTRA_ADDRESS, addressInput.getText().toString().trim());
        locationPicker.launch(intent);
    }

    private void promptForRoomName() {
        EditText input = new EditText(this);
        input.setHint("e.g. Living room, Bedroom 1, Kitchen");
        new AlertDialog.Builder(this)
                .setTitle("Which room are these photos for?")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Choose photos", (dialog, which) -> {
                    String room = input.getText().toString().trim();
                    if (room.isEmpty()) {
                        Toast.makeText(this, "Enter a room name first.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    pendingRoomName = room;
                    roomPhotoPicker.launch("image/*");
                }).show();
    }

    private void renderPropertyPhotos() {
        propertyPhotoPreview.removeAllViews();
        for (int i = 0; i < propertyPhotos.size(); i++) {
            final int photoIndex = i;
            ImageView image = thumbnail();
            Glide.with(this).load(propertyPhotos.get(i)).centerCrop().into(image);
            image.setContentDescription(i == 0 ? "Cover photo" : "Property photo " + (i + 1));
            image.setOnClickListener(v -> {
                propertyPhotos.remove(photoIndex);
                renderPropertyPhotos();
            });
            propertyPhotoPreview.addView(image);
        }
        propertyPhotosButton.setText(propertyPhotos.isEmpty()
                ? "Choose property photos" : "Add or remove photos · " + propertyPhotos.size() + "/12");
    }

    private void renderRoomPhotos() {
        roomPhotoList.removeAllViews();
        for (Map.Entry<String, List<Uri>> entry : roomPhotos.entrySet()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(8), 0, dp(4));
            TextView label = new TextView(this);
            label.setText(entry.getKey() + " · " + entry.getValue().size() + " photo(s)");
            label.setTextColor(getColor(R.color.text_primary));
            row.addView(label);
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            for (Uri uri : entry.getValue()) {
                ImageView image = thumbnail();
                Glide.with(this).load(uri).centerCrop().into(image);
                strip.addView(image);
            }
            android.widget.HorizontalScrollView photoScroll = new android.widget.HorizontalScrollView(this);
            photoScroll.setHorizontalScrollBarEnabled(false);
            photoScroll.addView(strip);
            row.addView(photoScroll);
            roomPhotoList.addView(row);
        }
        roomPhotosButton.setText(roomPhotos.isEmpty() ? "Add photos for a room" : "Add another room or room photos");
    }

    private ImageView thumbnail() {
        ImageView image = new ImageView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(92), dp(76));
        params.setMargins(0, 0, dp(8), 0);
        image.setLayoutParams(params);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundResource(R.drawable.ic_image_placeholder);
        return image;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void publishProperty() {
        if (publishing) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getPhoneNumber() == null || user.getPhoneNumber().trim().isEmpty()) {
            Toast.makeText(this, "Verify your phone in Profile before publishing.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        String title = titleInput.getText().toString().trim();
        String rawPrice = priceInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        boolean customType = typeSpinner.getSelectedItemPosition() == typeSpinner.getCount() - 1;
        String propertyType = customType ? customTypeInput.getText().toString().trim()
                : String.valueOf(typeSpinner.getSelectedItem());
        if (propertyType.isEmpty() || propertyType.length() > 40) {
            customTypeInput.setError("Enter a property type up to 40 characters");
            customTypeInput.requestFocus();
            return;
        }
        if (title.length() < 3 || title.length() > 80) {
            titleInput.setError("Enter a title between 3 and 80 characters");
            titleInput.requestFocus();
            return;
        }
        if (rawPrice.isEmpty()) {
            priceInput.setError("Enter the price");
            priceInput.requestFocus();
            return;
        }
        if (propertyPhotos.isEmpty()) {
            Toast.makeText(this, "Add at least one property photo.", Toast.LENGTH_LONG).show();
            return;
        }
        if (selectedLocation == null || address.isEmpty()) {
            Toast.makeText(this, "Choose the property point on the map and confirm its address.", Toast.LENGTH_LONG).show();
            return;
        }

        final String normalizedPrice;
        try {
            BigDecimal price = new BigDecimal(rawPrice);
            if (price.signum() <= 0) throw new NumberFormatException();
            normalizedPrice = price.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException exception) {
            priceInput.setError("Enter a valid price greater than zero");
            priceInput.requestFocus();
            return;
        }

        publishing = true;
        publishButton.setEnabled(false);
        publishButton.setText("Uploading photos…");
        if (pendingPropertyId == null) {
            pendingPropertyId = db.collection("properties").document().getId();
        }
        String propertyId = pendingPropertyId;
        final LatLng propertyLocation = selectedLocation;
        uploadUris(propertyId, "photos", "Property photos", new ArrayList<>(propertyPhotos), 0,
                new ArrayList<>(), propertyUrls -> {
            uploadRoom(propertyId, new ArrayList<>(roomPhotos.entrySet()), 0, new HashMap<>(), roomUrls -> {
                Map<String, Object> property = new HashMap<>();
                property.put("id", propertyId);
                if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                    property.put("ownerId", FirebaseAuth.getInstance().getCurrentUser().getUid());
                }
                property.put("title", title);
                property.put("price", normalizedPrice);
                property.put("type", propertyType);
                property.put("description", descriptionInput.getText().toString().trim());
                property.put("bedrooms", parseOptionalInteger(bedroomsInput.getText().toString()));
                property.put("bathrooms", parseOptionalInteger(bathroomsInput.getText().toString()));
                property.put("area", areaInput.getText().toString().trim());
                property.put("address", address);
                property.put("latitude", propertyLocation.latitude);
                property.put("longitude", propertyLocation.longitude);
                property.put("imageUrl", propertyUrls.get(0));
                property.put("imageUrls", propertyUrls);
                property.put("roomImages", roomUrls);
                property.put("createdAt", System.currentTimeMillis());
                publishButton.setText("Saving listing…");
                db.collection("properties").document(propertyId).set(property)
                        .addOnSuccessListener(unused -> {
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(this, "Property published.", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(error -> {
                            String detail = error.getLocalizedMessage();
                            String message = "Could not publish the property";
                            if (detail != null && !detail.trim().isEmpty()) message += ": " + detail;
                            Toast.makeText(getApplicationContext(), message, Toast.LENGTH_LONG).show();
                            if (!isFinishing() && !isDestroyed()) failPublish("Publish failed. Review the details and try again.");
                        });
                // Firestore persists local writes and syncs them when the network is available.
                // Return to the app immediately instead of keeping the user on a spinner while
                // waiting for the server acknowledgement.
                publishing = false;
                Toast.makeText(this, "Listing submitted. It will sync with your account now.", Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }

    private Integer parseOptionalInteger(String value) {
        try { return value.trim().isEmpty() ? null : Integer.parseInt(value.trim()); }
        catch (NumberFormatException ignored) { return null; }
    }

    private interface UrlsCallback { void onComplete(List<String> urls); }
    private interface RoomsCallback { void onComplete(Map<String, List<String>> urls); }

    private void uploadUris(String propertyId, String folder, String progressLabel, List<Uri> uris, int index,
                            List<String> urls, UrlsCallback callback) {
        if (index >= uris.size()) {
            callback.onComplete(urls);
            return;
        }
        String bucket = getString(R.string.supabase_bucket).trim();
        String supabaseUrl = getString(R.string.supabase_url).trim();
        String publishableKey = getString(R.string.supabase_publishable_key).trim();
        if (bucket.isEmpty() || supabaseUrl.isEmpty() || publishableKey.isEmpty()) {
            failPublish("Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in local.properties, then rebuild the app.");
            return;
        }
        publishButton.setText("Uploading " + progressLabel + " " + (index + 1) + "/" + uris.size() + "…");
        String objectPath = "properties/" + propertyId + "/" + folder + "/"
                + java.util.UUID.randomUUID().toString() + ".jpg";
        SupabaseStorageUploader.upload(this, uris.get(index), supabaseUrl, publishableKey, bucket, objectPath,
                imageUrl -> {
            urls.add(imageUrl);
            uploadUris(propertyId, folder, progressLabel, uris, index + 1, urls, callback);
        }, error -> failPublish("Photo upload failed: " + error));
    }

    private void uploadRoom(String propertyId, List<Map.Entry<String, List<Uri>>> rooms, int index,
                            Map<String, List<String>> result, RoomsCallback callback) {
        if (index >= rooms.size()) {
            callback.onComplete(result);
            return;
        }
        Map.Entry<String, List<Uri>> room = rooms.get(index);
        String safeFolder = room.getKey().replaceAll("[^a-zA-Z0-9_-]", "_");
        uploadUris(propertyId, "rooms/" + safeFolder, room.getKey() + " photos",
                room.getValue(), 0, new ArrayList<>(), urls -> {
            result.put(room.getKey(), urls);
            uploadRoom(propertyId, rooms, index + 1, result, callback);
        });
    }

    private void failPublish(String message) {
        publishing = false;
        publishButton.setEnabled(true);
        publishButton.setText("Publish home");
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (pendingPropertyId != null) outState.putString(STATE_PENDING_PROPERTY_ID, pendingPropertyId);
        super.onSaveInstanceState(outState);
    }

}
