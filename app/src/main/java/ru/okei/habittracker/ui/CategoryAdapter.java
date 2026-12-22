package ru.okei.habittracker.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import ru.okei.habittracker.R;
import ru.okei.habittracker.model.Category;

/** Список категорий с цветной иконкой и числом активных привычек. */
public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryVH> {
    public interface Listener {
        void onEdit(Category category);
        void onMenu(Category category, View anchor);
    }

    private final Context context;
    private final Listener listener;
    private final List<Category> items = new ArrayList<>();

    public CategoryAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void submit(List<Category> categories) {
        items.clear();
        items.addAll(categories);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new CategoryVH(LayoutInflater.from(context).inflate(R.layout.item_category, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryVH h, int position) {
        Category c = items.get(position);
        int fallback = ContextCompat.getColor(context, R.color.primary);
        int color = CategoryVisuals.parseColor(c.color, fallback);
        h.iconWrap.getBackground().mutate().setTint((color & 0x00FFFFFF) | (0x28 << 24));
        h.icon.setImageResource(CategoryVisuals.iconRes(c.icon));
        h.icon.setImageTintList(ColorStateList.valueOf(color));
        h.name.setText(c.name);
        h.count.setText(RussianPlurals.categoryHabits(context, c.habitCount));
        h.more.setContentDescription(context.getString(R.string.category_more, c.name));
        h.more.setOnClickListener(v -> listener.onMenu(c, v));
        h.itemView.setOnClickListener(v -> listener.onEdit(c));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class CategoryVH extends RecyclerView.ViewHolder {
        final View iconWrap;
        final ImageView icon;
        final TextView name, count;
        final ImageButton more;

        CategoryVH(@NonNull View itemView) {
            super(itemView);
            iconWrap = itemView.findViewById(R.id.category_icon_wrap);
            icon = itemView.findViewById(R.id.category_icon);
            name = itemView.findViewById(R.id.category_name);
            count = itemView.findViewById(R.id.category_count);
            more = itemView.findViewById(R.id.category_more);
        }
    }
}
