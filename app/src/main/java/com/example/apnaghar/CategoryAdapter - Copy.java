package com.example.apnaghar;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.android.material.card.MaterialCardView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {

    private List<Category> categoryList;
    private String selectedCategory = "All";
    private OnCategoryClickListener listener;

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }

    public CategoryAdapter(List<Category> categoryList) {
        this.categoryList = categoryList;
    }

    public void setOnCategoryClickListener(OnCategoryClickListener listener) {
        this.listener = listener;
    }

    public void setSelectedCategory(String categoryName) {
        selectedCategory = categoryName == null ? "All" : categoryName;
        notifyDataSetChanged();
    }

    public void setCategories(List<Category> categories) {
        categoryList = categories == null ? new java.util.ArrayList<>() : categories;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.list_item_category, parent, false);
        return new CategoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
        Category category = categoryList.get(position);
        holder.bind(category, category.getName().equalsIgnoreCase(selectedCategory));
        holder.itemView.setOnClickListener(v -> {
            UiMotion.press(holder.cardCategory);
            selectedCategory = category.getName();
            notifyDataSetChanged();
            if (listener != null) listener.onCategoryClick(category);
        });
    }

    @Override
    public int getItemCount() {
        return categoryList.size();
    }

    static class CategoryViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewCategoryIcon;
        TextView textViewCategoryName;
        MaterialCardView cardCategory;

        CategoryViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewCategoryIcon = itemView.findViewById(R.id.imageViewCategoryIcon);
            textViewCategoryName = itemView.findViewById(R.id.textViewCategoryName);
            cardCategory = itemView.findViewById(R.id.cardCategory);
        }

        void bind(Category category, boolean selected) {
            imageViewCategoryIcon.setImageResource(category.getIconResId());
            imageViewCategoryIcon.setContentDescription(category.getName());
            textViewCategoryName.setText(category.getName());
            cardCategory.setCardBackgroundColor(ContextCompat.getColor(itemView.getContext(),
                    selected ? R.color.brand_soft : R.color.surface));
            cardCategory.setStrokeColor(ContextCompat.getColor(itemView.getContext(),
                    selected ? R.color.brand_primary : R.color.outline));
            cardCategory.setStrokeWidth(selected ? 2 : 1);
        }
    }
}
