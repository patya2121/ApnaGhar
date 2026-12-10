package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PropertyDetailsActivity extends AppCompatActivity implements OnMapReadyCallback {

    private ImageView coverImage;
    private TextView titleText, priceText, factsText, descriptionText, addressText;
    private LinearLayout gallery, roomPhotos;
    private MapView mapView;
    private MaterialButton openMapButton;
    private LatLng location;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_property_details);
        coverImage = findViewById(R.id.imageViewDetailPhoto);
        titleText = findViewById(R.id.textViewDetailTitle);
        priceText = findViewById(R.id.textViewDetailPrice);
        factsText = findViewById(R.id.textViewDetailFacts);
        descriptionText = findViewById(R.id.textViewDetailDescription);
        addressText = findViewById(R.id.textViewDetailAddress);
        UiMotion.enter(coverImage, 0);
        UiMotion.enter(titleText, 55);
        UiMotion.enter(findViewById(R.id.textViewDetailFacts), 100);
        gallery = findViewById(R.id.detailGallery);
        roomPhotos = findViewById(R.id.detailRoomPhotos);
        openMapButton = findViewById(R.id.buttonOpenMap);
        openMapButton.setOnClickListener(v -> openExternalMap());

        mapView = findViewById(R.id.detailMap);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(this);

        String propertyId = getIntent().getStringExtra("property_id");
        if (propertyId == null || propertyId.trim().isEmpty()) {
            Toast.makeText(this, "This home is unavailable.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        FirebaseFirestore.getInstance().collection("properties").document(propertyId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        Toast.makeText(this, "This home is no longer available.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    Property property = Property.fromSnapshot(document);
                    titleText.setText(property.getTitle() == null ? "Home" : property.getTitle());
                    priceText.setText(property.getDisplayPrice());
                    Glide.with(this).load(property.getImageUrl())
                            .placeholder(R.drawable.ic_image_placeholder)
                            .error(R.drawable.ic_image_placeholder).centerCrop().into(coverImage);
                    Object bedrooms = document.get("bedrooms");
                    Object bathrooms = document.get("bathrooms");
                    String area = stringValue(document.get("area"));
                    String type = stringValue(document.get("type"));
                    StringBuilder facts = new StringBuilder();
                    appendFact(facts, type);
                    appendFact(facts, bedrooms == null ? null : bedrooms + " bedrooms");
                    appendFact(facts, bathrooms == null ? null : bathrooms + " bathrooms");
                    appendFact(facts, area.isEmpty() ? null : area + " sq ft");
                    factsText.setText(facts.toString());
                    String description = stringValue(document.get("description"));
                    descriptionText.setText(description);
                    descriptionText.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
                    addressText.setText(stringValue(document.get("address")));

                    Object lat = document.get("latitude"), lng = document.get("longitude");
                    if (lat instanceof Number && lng instanceof Number) {
                        location = new LatLng(((Number) lat).doubleValue(), ((Number) lng).doubleValue());
                        openMapButton.setVisibility(View.VISIBLE);
                        updateMapMarker();
                    } else {
                        mapView.setVisibility(View.GONE);
                        openMapButton.setVisibility(View.GONE);
                    }
                    displayGallery(document.get("imageUrls"));
                    displayRoomPhotos(document.get("roomImages"));
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(this, "Could not load this home. Check your connection and try again.",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private String stringValue(Object value) { return value == null ? "" : String.valueOf(value).trim(); }

    private void appendFact(StringBuilder facts, String fact) {
        if (fact == null || fact.trim().isEmpty()) return;
        if (facts.length() > 0) facts.append("  ·  ");
        facts.append(fact);
    }

    private void displayGallery(Object value) {
        if (!(value instanceof List)) return;
        for (Object item : (List<?>) value) {
            if (!(item instanceof String)) continue;
            ImageView image = new ImageView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(112), dp(84));
            params.setMargins(0, 0, dp(8), 0);
            image.setLayoutParams(params);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setContentDescription("Property photo");
            Glide.with(this).load(item).placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder).centerCrop().into(image);
            gallery.addView(image);
        }
    }

    private void displayRoomPhotos(Object value) {
        if (!(value instanceof Map)) {
            findViewById(R.id.detailRoomPhotos).setVisibility(View.GONE);
            return;
        }
        Map<?, ?> rooms = (Map<?, ?>) value;
        for (Map.Entry<?, ?> entry : rooms.entrySet()) {
            LinearLayout group = new LinearLayout(this);
            group.setOrientation(LinearLayout.VERTICAL);
            group.setPadding(0, dp(8), 0, dp(2));
            TextView label = new TextView(this);
            label.setText(String.valueOf(entry.getKey()));
            label.setTextColor(getColor(R.color.text_primary));
            label.setTextSize(15);
            group.addView(label);
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            if (entry.getValue() instanceof List) {
                for (Object url : (List<?>) entry.getValue()) {
                    if (!(url instanceof String)) continue;
                    ImageView image = new ImageView(this);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(112), dp(84));
                    params.setMargins(0, dp(5), dp(8), 0);
                    image.setLayoutParams(params);
                    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    image.setContentDescription(String.valueOf(entry.getKey()) + " photo");
                    Glide.with(this).load(url).placeholder(R.drawable.ic_image_placeholder)
                            .error(R.drawable.ic_image_placeholder).centerCrop().into(image);
                    strip.addView(image);
                }
            }
            android.widget.HorizontalScrollView photoScroll = new android.widget.HorizontalScrollView(this);
            photoScroll.setHorizontalScrollBarEnabled(false);
            photoScroll.addView(strip);
            group.addView(photoScroll);
            roomPhotos.addView(group);
        }
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onMapReady(GoogleMap map) { updateMapMarker(map); }

    private void updateMapMarker() {
        if (mapView != null) mapView.getMapAsync(this::updateMapMarker);
    }

    private void updateMapMarker(GoogleMap map) {
        if (location == null) return;
        map.addMarker(new MarkerOptions().position(location).title("Property location"));
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(location, 15f));
        map.getUiSettings().setScrollGesturesEnabled(false);
        map.getUiSettings().setZoomGesturesEnabled(false);
    }

    private void openExternalMap() {
        if (location == null) return;
        String label = Uri.encode(addressText.getText().toString());
        Uri uri = Uri.parse(String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)", location.latitude,
                location.longitude, location.latitude, location.longitude, label));
        startActivity(new Intent(Intent.ACTION_VIEW, uri));
    }

    @Override protected void onStart() { super.onStart(); mapView.onStart(); }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause() { mapView.onPause(); super.onPause(); }
    @Override protected void onStop() { mapView.onStop(); super.onStop(); }
    @Override protected void onDestroy() { mapView.onDestroy(); super.onDestroy(); }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }
    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }
}
