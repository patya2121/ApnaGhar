package com.example.apnaghar;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PropertyAdapter extends RecyclerView.Adapter<PropertyAdapter.PropertyViewHolder> {

    private List<Property> propertyList;
    private final Set<String> favoriteIds = new HashSet<>();
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onFavoriteClick(Property property);
        void onItemClick(Property property);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public PropertyAdapter(List<Property> propertyList) {
        this.propertyList = propertyList;
    }

    public void updateList(List<Property> newList) {
        this.propertyList = newList == null ? new java.util.ArrayList<>() : newList;
        notifyDataSetChanged();
    }

    public void setFavoriteIds(Set<String> ids) {
        favoriteIds.clear();
        if (ids != null) favoriteIds.addAll(ids);
        notifyDataSetChanged();
    }

    public void setFavorite(String propertyId, boolean favorite) {
        if (propertyId == null) return;
        if (favorite) favoriteIds.add(propertyId);
        else favoriteIds.remove(propertyId);
        notifyDataSetChanged();
    }

    public boolean isFavorite(String propertyId) {
        return propertyId != null && favoriteIds.contains(propertyId);
    }

    @NonNull
    @Override
    public PropertyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.list_item_property, parent, false);
        return new PropertyViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PropertyViewHolder holder, int position) {
        Property property = propertyList.get(position);
        boolean favorite = isFavorite(property.getId());
        holder.bind(property, favorite);

        holder.imageViewFavorite.setOnClickListener(v -> {
            if (listener != null) listener.onFavoriteClick(property);
        });
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onItemClick(property);
        });
    }

    @Override
    public int getItemCount() {
        return propertyList.size();
    }

    static class PropertyViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewProperty;
        TextView textViewPropertyName;
        TextView textViewPropertyPrice;
        ImageView imageViewFavorite;

        PropertyViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewProperty = itemView.findViewById(R.id.imageViewProperty);
            textViewPropertyName = itemView.findViewById(R.id.textViewPropertyName);
            textViewPropertyPrice = itemView.findViewById(R.id.textViewPropertyPrice);
            imageViewFavorite = itemView.findViewById(R.id.imageViewFavorite);
        }

        void bind(Property property, boolean favorite) {
            String title = property.getTitle() == null || property.getTitle().trim().isEmpty()
                    ? "Home" : property.getTitle().trim();
            textViewPropertyName.setText(title);
            textViewPropertyPrice.setText(property.getDisplayPrice());
            imageViewProperty.setContentDescription(title + " photo");
            imageViewFavorite.setImageResource(favorite
                    ? R.drawable.ic_favorite_black_24dp
                    : R.drawable.ic_favorite_border_24dp);
            imageViewFavorite.setContentDescription(favorite
                    ? "Remove " + title + " from favorites"
                    : "Save " + title + " to favorites");

            if (property.getImageUrl() != null && !property.getImageUrl().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(property.getImageUrl())
                        .placeholder(R.drawable.ic_image_placeholder)
                        .error(R.drawable.ic_image_placeholder)
                        .centerCrop()
                        .into(imageViewProperty);
            } else {
                imageViewProperty.setImageResource(R.drawable.ic_image_placeholder);
            }
        }
    }
}