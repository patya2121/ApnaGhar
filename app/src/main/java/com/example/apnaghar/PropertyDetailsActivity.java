package com.example.apnaghar;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.view.View;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;

public class PropertyDetailsActivity extends AppCompatActivity {

    private ImageView imageViewDetailPhoto;
    private TextView textViewDetailTitle;
    private TextView textViewDetailPrice;
    private TextView textViewDetailAddress;
    private TextView textViewDetailDescription;
    private TextView textViewContactStatus;
    private MaterialButton buttonRequestContact;
    private FirebaseFirestore db;
    private String propertyId;
    private String ownerId;
    private String propertyTitle;

    @Override
    protected void onResume() {
        super.onResume();
        if (ownerId != null && buttonRequestContact != null
                && buttonRequestContact.getVisibility() == View.VISIBLE) refreshRequestState();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_property_details);

        db = FirebaseFirestore.getInstance();
        imageViewDetailPhoto = findViewById(R.id.imageViewDetailPhoto);
        textViewDetailTitle = findViewById(R.id.textViewDetailTitle);
        textViewDetailPrice = findViewById(R.id.textViewDetailPrice);
        textViewDetailAddress = findViewById(R.id.textViewDetailAddress);
        textViewDetailDescription = findViewById(R.id.textViewDetailDescription);
        textViewContactStatus = findViewById(R.id.textViewContactStatus);
        buttonRequestContact = findViewById(R.id.buttonRequestContact);

        propertyId = getIntent().getStringExtra("property_id");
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
                    propertyTitle = property.getTitle() == null ? "Home" : property.getTitle();
                    ownerId = document.getString("ownerId");
                    textViewDetailTitle.setText(propertyTitle);
                    textViewDetailPrice.setText(property.getDisplayPrice());
                    textViewDetailAddress.setText(property.getAddress() == null ? "Location not provided" : property.getAddress());
                    String description = document.getString("description");
                    textViewDetailDescription.setText(description == null || description.trim().isEmpty()
                            ? "No description provided." : description);
                    Glide.with(this)
                            .load(property.getImageUrl())
                            .placeholder(R.drawable.ic_image_placeholder)
                            .error(R.drawable.ic_image_placeholder)
                            .centerCrop()
                            .into(imageViewDetailPhoto);
                    configureContactAction();
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(this, "Could not load this home. Check your connection and try again.",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void configureContactAction() {
        FirebaseUser explorer = FirebaseAuth.getInstance().getCurrentUser();
        if (explorer == null || ownerId == null || ownerId.trim().isEmpty()) {
            buttonRequestContact.setVisibility(View.GONE);
            textViewContactStatus.setText("Contact requests are unavailable for this listing.");
            return;
        }
        if (ownerId.equals(explorer.getUid())) {
            buttonRequestContact.setVisibility(View.GONE);
            textViewContactStatus.setText("This is your property listing.");
            return;
        }
        buttonRequestContact.setVisibility(View.VISIBLE);
        buttonRequestContact.setOnClickListener(v -> requestContactDetails());
        refreshRequestState();
    }

    private String requestDocumentId(FirebaseUser explorer) {
        return propertyId + "_" + explorer.getUid();
    }

    private DocumentReference requestReference(FirebaseUser explorer) {
        return db.collection("contact_requests").document(requestDocumentId(explorer));
    }

    private void refreshRequestState() {
        FirebaseUser explorer = FirebaseAuth.getInstance().getCurrentUser();
        if (explorer == null) return;
        buttonRequestContact.setEnabled(false);
        requestReference(explorer).get().addOnSuccessListener(request -> {
            if (isFinishing()) return;
            if (!request.exists()) {
                buttonRequestContact.setText("Request contact details");
                textViewContactStatus.setText("Your contact details are shared only if the property owner approves.");
                buttonRequestContact.setEnabled(true);
                return;
            }
            String status = request.getString("status");
            if ("approved".equals(status)) {
                buttonRequestContact.setText("Contact request approved");
                textViewContactStatus.setText("Loading the owner’s approved contact details…");
                loadApprovedContact(explorer);
            } else if ("pending".equals(status)) {
                buttonRequestContact.setText("Request pending");
                textViewContactStatus.setText("The owner will share contact details only after approval.");
                buttonRequestContact.setEnabled(false);
            } else {
                buttonRequestContact.setText("Request contact details again");
                textViewContactStatus.setText("The owner declined the previous request. You may send another request.");
                buttonRequestContact.setEnabled(true);
            }
        }).addOnFailureListener(error -> {
            buttonRequestContact.setEnabled(true);
            textViewContactStatus.setText("Could not check request status. Try again.");
        });
    }

    private void requestContactDetails() {
        FirebaseUser explorer = FirebaseAuth.getInstance().getCurrentUser();
        if (explorer == null) return;
        buttonRequestContact.setEnabled(false);
        buttonRequestContact.setText("Sending request…");
        DocumentReference reference = requestReference(explorer);
        reference.get().addOnSuccessListener(existing -> {
            if (existing.exists() && !"declined".equals(existing.getString("status"))) {
                refreshRequestState();
                return;
            }
            String explorerName = explorer.getDisplayName();
            Map<String, Object> request = new HashMap<>();
            request.put("propertyId", propertyId);
            request.put("propertyTitle", propertyTitle == null ? "Home" : propertyTitle);
            request.put("propertyOwnerId", ownerId);
            request.put("explorerId", explorer.getUid());
            request.put("explorerName", explorerName == null || explorerName.trim().isEmpty()
                    ? "ApnaGhar explorer" : explorerName.trim());
            request.put("status", "pending");
            request.put("createdAt", FieldValue.serverTimestamp());
            if (existing.exists()) request.put("updatedAt", FieldValue.serverTimestamp());
            Task<Void> saveRequest = existing.exists()
                    ? reference.update("status", "pending", "createdAt", FieldValue.serverTimestamp(),
                            "updatedAt", FieldValue.serverTimestamp())
                    : reference.set(request);
            saveRequest.addOnSuccessListener(unused -> {
                buttonRequestContact.setText("Request pending");
                textViewContactStatus.setText("Request sent. The owner must approve before their contact details are shared.");
                Toast.makeText(this, "Contact request sent to the property owner.", Toast.LENGTH_LONG).show();
            }).addOnFailureListener(error -> {
                buttonRequestContact.setEnabled(true);
                buttonRequestContact.setText("Request contact details");
                Toast.makeText(this, "Could not send the request. Check the Firestore rules and try again.",
                        Toast.LENGTH_LONG).show();
            });
        }).addOnFailureListener(error -> {
            buttonRequestContact.setEnabled(true);
            buttonRequestContact.setText("Request contact details");
            Toast.makeText(this, "Could not check request status. Try again.", Toast.LENGTH_LONG).show();
        });
    }

    private void loadApprovedContact(FirebaseUser explorer) {
        db.collection("users").document(ownerId).collection("contact_shares")
                .document(requestDocumentId(explorer)).get()
                .addOnSuccessListener(shared -> {
                    if (!shared.exists()) {
                        textViewContactStatus.setText("The owner approved, but contact details could not be loaded. Try reopening this listing.");
                        return;
                    }
                    StringBuilder details = new StringBuilder("Owner approved sharing these details:\n");
                    appendContact(details, "Name", shared.getString("name"));
                    appendContact(details, "Phone", shared.getString("mobile"));
                    appendContact(details, "Email", shared.getString("email"));
                    textViewContactStatus.setText(details.toString().trim());
                    buttonRequestContact.setEnabled(false);
                })
                .addOnFailureListener(error -> textViewContactStatus.setText(
                        "Contact details are private and could not be loaded. Check the published Firestore rules."));
    }

    private void appendContact(StringBuilder details, String label, String value) {
        if (value != null && !value.trim().isEmpty()) details.append("\n").append(label).append(": ").append(value.trim());
    }
}
