package com.example.apnaghar;

import com.google.firebase.firestore.DocumentSnapshot;

import java.text.NumberFormat;
import java.util.Locale;

public class Property {
    private String id;
    private String title;
    private String price;
    private String imageUrl;
    private String type;

    public Property() {
        // Required empty constructor for Firestore.
    }

    public Property(String id, String title, String price, String imageUrl) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.imageUrl = imageUrl;
    }

    public Property(String id, String title, String price) {
        this(id, title, price, null);
    }

    public static Property fromSnapshot(DocumentSnapshot document) {
        Property property = new Property();
        property.setId(document.getId());
        property.setTitle(asString(document.get("title")));
        property.setPrice(asString(document.get("price")));
        property.setImageUrl(asString(document.get("imageUrl")));
        property.setType(asString(document.get("type")));
        return property;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDisplayPrice() {
        if (price == null || price.trim().isEmpty()) return "Price on request";
        String normalized = price.replaceAll("[,\\s₹]", "");
        try {
            double amount = Double.parseDouble(normalized);
            if (!Double.isFinite(amount) || amount < 0) return "₹ " + price.trim();
            NumberFormat formatter = NumberFormat.getNumberInstance(new Locale("en", "IN"));
            formatter.setMaximumFractionDigits(amount == Math.rint(amount) ? 0 : 2);
            return "₹ " + formatter.format(amount);
        } catch (NumberFormatException ignored) {
            return "₹ " + price.trim();
        }
    }
    public String getPrice() {
        return price;
    }

    public void setPrice(String price) {
        this.price = price;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}