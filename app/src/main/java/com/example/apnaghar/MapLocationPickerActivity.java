package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Locale;

public class MapLocationPickerActivity extends AppCompatActivity implements OnMapReadyCallback {
    public static final String EXTRA_LATITUDE = "selected_latitude";
    public static final String EXTRA_LONGITUDE = "selected_longitude";
    public static final String EXTRA_ADDRESS = "selected_address";

    private TextView coordinatesText;
    private TextView addressText;
    private GoogleMap googleMap;
    private LatLng selectedLocation;
    private Marker selectedMarker;
    private String selectedAddress = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map_location_picker);

        coordinatesText = findViewById(R.id.textPickerCoordinates);
        addressText = findViewById(R.id.textPickerAddress);
        MaterialButton confirmButton = findViewById(R.id.buttonConfirmMapLocation);
        confirmButton.setOnClickListener(v -> confirmLocation());

        Intent input = getIntent();
        selectedAddress = input.getStringExtra(EXTRA_ADDRESS);
        if (selectedAddress == null) selectedAddress = "";
        if (input.hasExtra(EXTRA_LATITUDE) && input.hasExtra(EXTRA_LONGITUDE)) {
            selectedLocation = new LatLng(input.getDoubleExtra(EXTRA_LATITUDE, 0),
                    input.getDoubleExtra(EXTRA_LONGITUDE, 0));
            updateSelectionLabels();
        }

        SupportMapFragment mapFragment = SupportMapFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.locationMapContainer, mapFragment)
                .commit();
        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.getUiSettings().setMapToolbarEnabled(false);
        googleMap.getUiSettings().setZoomGesturesEnabled(true);
        googleMap.getUiSettings().setScrollGesturesEnabled(true);
        googleMap.getUiSettings().setRotateGesturesEnabled(true);
        googleMap.getUiSettings().setTiltGesturesEnabled(true);
        googleMap.setMinZoomPreference(3f);
        googleMap.setMaxZoomPreference(21f);

        if (selectedLocation != null) {
            selectedMarker = googleMap.addMarker(new MarkerOptions()
                    .position(selectedLocation).title("Property location"));
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(selectedLocation, 16f));
        } else {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(20.5937, 78.9629), 5f));
        }

        googleMap.setOnMapClickListener(point -> {
            selectedLocation = point;
            selectedAddress = "";
            if (selectedMarker == null) {
                selectedMarker = googleMap.addMarker(new MarkerOptions()
                        .position(point).title("Property location"));
            } else {
                selectedMarker.setPosition(point);
            }
            updateSelectionLabels();
            resolveAddress(point);
        });
    }

    private void updateSelectionLabels() {
        if (selectedLocation == null) {
            coordinatesText.setText("No location selected");
            addressText.setText("Tap the map to select a point");
            return;
        }
        coordinatesText.setText(String.format(Locale.getDefault(), "Selected: %.5f, %.5f",
                selectedLocation.latitude, selectedLocation.longitude));
        addressText.setText(selectedAddress.trim().isEmpty()
                ? "Location selected. Address can be entered on the previous screen."
                : selectedAddress);
    }

    private void resolveAddress(LatLng point) {
        addressText.setText("Finding address…");
        if (!Geocoder.isPresent()) {
            addressText.setText("Location selected. Enter its address on the previous screen.");
            return;
        }
        new Thread(() -> {
            try {
                List<Address> results = new Geocoder(this, Locale.getDefault())
                        .getFromLocation(point.latitude, point.longitude, 1);
                if (results != null && !results.isEmpty()) {
                    String result = results.get(0).getAddressLine(0);
                    if (result != null && !result.trim().isEmpty()) {
                        runOnUiThread(() -> {
                            if (point.equals(selectedLocation)) {
                                selectedAddress = result;
                                addressText.setText(result);
                            }
                        });
                        return;
                    }
                }
            } catch (Exception ignored) {
                // Address entry remains available on the property form.
            }
            runOnUiThread(() -> {
                if (point.equals(selectedLocation)) {
                    addressText.setText("Location selected. Enter its address on the previous screen.");
                }
            });
        }).start();
    }

    private void confirmLocation() {
        if (selectedLocation == null) {
            Toast.makeText(this, "Tap the map to choose a location first.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent result = new Intent();
        result.putExtra(EXTRA_LATITUDE, selectedLocation.latitude);
        result.putExtra(EXTRA_LONGITUDE, selectedLocation.longitude);
        result.putExtra(EXTRA_ADDRESS, selectedAddress);
        setResult(RESULT_OK, result);
        finish();
    }
}
