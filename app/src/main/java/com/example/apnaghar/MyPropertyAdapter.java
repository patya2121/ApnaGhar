package com.example.apnaghar;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.HashSet;
import java.util.Set;

final class MyPropertyAdapter extends RecyclerView.Adapter<MyPropertyAdapter.Holder> {
    interface PropertyAction { void run(Property property); }
    private List<Property> properties;
    private final PropertyAction editAction;
    private final PropertyAction deleteAction;
    private final Set<String> animatedIds = new HashSet<>();

    MyPropertyAdapter(List<Property> properties, PropertyAction editAction, PropertyAction deleteAction) {
        this.properties = properties;
        this.editAction = editAction;
        this.deleteAction = deleteAction;
    }

    void update(List<Property> values) {
        properties = values;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.list_item_my_property, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Property property = properties.get(position);
        if (property.getId() != null && animatedIds.add(property.getId())) {
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationY(12f);
            holder.itemView.animate().alpha(1f).translationY(0f)
                    .setStartDelay(Math.min(position * 45L, 160L)).setDuration(240).start();
        }
        String title = property.getTitle() == null || property.getTitle().trim().isEmpty()
                ? "My property" : property.getTitle().trim();
        holder.title.setText(title);
        holder.price.setText(property.getDisplayPrice());
        holder.image.setContentDescription(title + " photo");
        if (property.getImageUrl() == null || property.getImageUrl().trim().isEmpty()) {
            holder.image.setImageResource(R.drawable.ic_image_placeholder);
        } else {
            Glide.with(holder.image).load(property.getImageUrl())
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder).centerCrop().into(holder.image);
        }
        holder.edit.setOnClickListener(view -> editAction.run(property));
        holder.delete.setOnClickListener(view -> deleteAction.run(property));
    }

    @Override
    public int getItemCount() { return properties.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView title;
        final TextView price;
        final MaterialButton edit;
        final MaterialButton delete;

        Holder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.myPropertyImage);
            title = itemView.findViewById(R.id.myPropertyTitle);
            price = itemView.findViewById(R.id.myPropertyPrice);
            edit = itemView.findViewById(R.id.buttonEditMyProperty);
            delete = itemView.findViewById(R.id.buttonDeleteMyProperty);
        }
    }
}
