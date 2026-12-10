package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;

public class PropertyDetailsActivity extends AppCompatActivity {

    private ImageView imageViewDetailPhoto;
    private TextView textViewDetailTitle;
    private TextView textViewDetailPrice;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_property_details);

        db = FirebaseFirestore.getInstance();
        imageViewDetailPhoto = findViewById(R.id.imageViewDetailPhoto);
        textViewDetailTitle = findViewById(R.id.textViewDetailTitle);
        textViewDetailPrice = findViewById(R.id.textViewDetailPrice);

        String propertyId = getIntent().getStringExtra("property_id");
        if (propertyId == null || propertyId.trim().isEmpty()) {
            Toast.makeText(this, "This home is unavailable.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db.collection("properties").document(propertyId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        Toast.makeText(this, "This home is no longer available.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    Property property = Property.fromSnapshot(document);
                    textViewDetailTitle.setText(property.getTitle() == null ? "Home" : property.getTitle());
                    textViewDetailPrice.setText(property.getDisplayPrice());
                    Glide.with(this)
                            .load(property.getImageUrl())
                            .placeholder(R.drawable.ic_image_placeholder)
                            .error(R.drawable.ic_image_placeholder)
                            .centerCrop()
                            .into(imageViewDetailPhoto);
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(this, "Could not load this home. Check your connection and try again.",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }
}