package com.example.shoestore.ui.adapter;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.example.shoestore.databinding.ItemStockBinding;
import com.example.shoestore.model.Product;
import com.example.shoestore.model.ProductVariant;
import com.example.shoestore.repository.ProductRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StockAdapter extends RecyclerView.Adapter<StockAdapter.StockViewHolder> {
    private List<Product> products = new ArrayList<>();
    private ProductRepository productRepository;

    public StockAdapter(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public void setProducts(List<Product> products) {
        this.products = products != null ? products : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StockViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemStockBinding binding = ItemStockBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new StockViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull StockViewHolder holder, int position) {
        holder.bind(products.get(position));
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    public static void showUpdateVariantStockDialog(Context context, Product product, ProductRepository repository) {
        if (product == null) return;

        float density = context.getResources().getDisplayMetrics().density;
        int padding16 = (int) (16 * density);
        int padding8 = (int) (8 * density);
        int padding4 = (int) (4 * density);
        int padding12 = (int) (12 * density);
        int cellWidth = (int) (70 * density);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(padding16, padding8, padding16, padding8);

        // Header showing total stock ("Tổng: X")
        TextView tvTotalStock = new TextView(context);
        tvTotalStock.setTextSize(16);
        tvTotalStock.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTotalStock.setTextColor(0xFF0F172A);
        tvTotalStock.setPadding(0, 0, 0, padding12);
        mainLayout.addView(tvTotalStock);

        String[] sizes = (product.getSizes() != null && !product.getSizes().isEmpty())
                ? product.getSizes().split(",") : new String[]{"FreeSize"};
        String[] colors = (product.getColors() != null && !product.getColors().isEmpty())
                ? product.getColors().split(",") : new String[]{"Tiêu chuẩn"};

        List<String> validSizes = new ArrayList<>();
        for (String s : sizes) {
            String st = s.trim();
            if (!st.isEmpty()) validSizes.add(st);
        }

        List<String> validColors = new ArrayList<>();
        for (String c : colors) {
            String ct = c.trim();
            if (!ct.isEmpty()) validColors.add(ct);
        }

        Map<String, EditText> cellInputMap = new HashMap<>();

        // ScrollViews for Grid
        ScrollView verticalScrollView = new ScrollView(context);
        HorizontalScrollView horizontalScrollView = new HorizontalScrollView(context);
        TableLayout tableLayout = new TableLayout(context);

        // --- Header Row (Colors) ---
        TableRow headerRow = new TableRow(context);
        headerRow.setBackgroundColor(0xFFF1F5F9);

        TextView tvCornerHeader = new TextView(context);
        tvCornerHeader.setText("Size \\ Màu");
        tvCornerHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCornerHeader.setTextSize(13);
        tvCornerHeader.setTextColor(0xFF334155);
        tvCornerHeader.setGravity(Gravity.CENTER);
        tvCornerHeader.setPadding(padding8, padding8, padding8, padding8);
        headerRow.addView(tvCornerHeader);

        for (String color : validColors) {
            TextView tvColorHeader = new TextView(context);
            tvColorHeader.setText(color);
            tvColorHeader.setTypeface(null, android.graphics.Typeface.BOLD);
            tvColorHeader.setTextSize(13);
            tvColorHeader.setTextColor(0xFF334155);
            tvColorHeader.setGravity(Gravity.CENTER);
            tvColorHeader.setPadding(padding8, padding8, padding8, padding8);
            tvColorHeader.setMinWidth(cellWidth);
            headerRow.addView(tvColorHeader);
        }

        tableLayout.addView(headerRow);

        // Live calculation of total stock
        Runnable updateTotalStockRunnable = () -> {
            int totalSum = 0;
            for (Map.Entry<String, EditText> entry : cellInputMap.entrySet()) {
                EditText et = entry.getValue();
                if (et != null && et.isEnabled()) {
                    String str = et.getText().toString().trim();
                    if (!str.isEmpty()) {
                        try {
                            totalSum += Integer.parseInt(str);
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
            tvTotalStock.setText("Tổng: " + totalSum);
        };

        TextWatcher cellWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateTotalStockRunnable.run();
            }
        };

        Map<String, ProductVariant> existingVariants = product.getVariants();

        // --- Data Rows (Sizes) ---
        for (String size : validSizes) {
            TableRow dataRow = new TableRow(context);

            TextView tvSizeHeader = new TextView(context);
            tvSizeHeader.setText(size);
            tvSizeHeader.setTypeface(null, android.graphics.Typeface.BOLD);
            tvSizeHeader.setTextSize(13);
            tvSizeHeader.setTextColor(0xFF334155);
            tvSizeHeader.setGravity(Gravity.CENTER);
            tvSizeHeader.setPadding(padding8, padding8, padding8, padding8);
            tvSizeHeader.setBackgroundColor(0xFFF8FAFC);
            dataRow.addView(tvSizeHeader);

            for (String color : validColors) {
                String variantKey = Product.buildVariantKey(size, color);
                EditText etCell = new EditText(context);
                etCell.setInputType(InputType.TYPE_CLASS_NUMBER);
                etCell.setGravity(Gravity.CENTER);
                etCell.setTextSize(14);
                etCell.setPadding(padding4, padding4, padding4, padding4);

                TableRow.LayoutParams cellParams = new TableRow.LayoutParams(
                        cellWidth,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                cellParams.setMargins(padding4, padding4, padding4, padding4);
                etCell.setLayoutParams(cellParams);

                boolean variantExists = existingVariants != null && existingVariants.containsKey(variantKey);
                if (variantExists) {
                    int stock = product.getStockForVariantKey(variantKey);
                    etCell.setText(String.valueOf(stock));
                    etCell.setEnabled(true);
                    etCell.addTextChangedListener(cellWatcher);
                } else {
                    etCell.setText("");
                    etCell.setEnabled(false);
                    etCell.setBackgroundColor(0xFFE2E8F0);
                }

                dataRow.addView(etCell);
                cellInputMap.put(variantKey, etCell);
            }

            tableLayout.addView(dataRow);
        }

        horizontalScrollView.addView(tableLayout);
        verticalScrollView.addView(horizontalScrollView);
        mainLayout.addView(verticalScrollView);

        updateTotalStockRunnable.run();

        new AlertDialog.Builder(context)
                .setTitle("Sửa tồn kho từng biến thể")
                .setMessage("Sản phẩm: " + product.getName())
                .setView(mainLayout)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    Map<String, Integer> updates = new HashMap<>();
                    for (Map.Entry<String, EditText> entry : cellInputMap.entrySet()) {
                        String key = entry.getKey();
                        EditText et = entry.getValue();
                        if (et == null || !et.isEnabled()) continue;

                        String strVal = et.getText().toString().trim();
                        int val = 0; // rỗng coi như 0
                        if (!strVal.isEmpty()) {
                            try {
                                val = Integer.parseInt(strVal);
                                if (val < 0) {
                                    Toast.makeText(context, "Tồn kho phải là số nguyên >= 0", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                            } catch (NumberFormatException e) {
                                Toast.makeText(context, "Số lượng không hợp lệ", Toast.LENGTH_SHORT).show();
                                return;
                            }
                        }

                        int oldVal = product.getStockForVariantKey(key);
                        if (val != oldVal || !product.getVariants().containsKey(key)) {
                            updates.put(key, val);
                        }
                    }

                    if (!updates.isEmpty() && repository != null) {
                        repository.updateVariantStock(product, updates, "Nhân viên");
                        Toast.makeText(context, "Đã cập nhật tồn kho biến thể thành công!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(context, "Không có thay đổi nào", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    class StockViewHolder extends RecyclerView.ViewHolder {
        private ItemStockBinding binding;

        public StockViewHolder(ItemStockBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Product product) {
            binding.tvProductName.setText(product.getName());
            int stock = product.getStock();

            if (stock <= 0) {
                binding.tvStock.setText("HẾT HÀNG (0 đôi)");
                binding.tvStock.setTextColor(android.graphics.Color.parseColor("#D0343C"));
                binding.tvStock.setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (stock < ProductRepository.LOW_STOCK_THRESHOLD) {
                binding.tvStock.setText("SẮP HẾT (" + stock + " đôi)");
                binding.tvStock.setTextColor(android.graphics.Color.parseColor("#E65100"));
                binding.tvStock.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                binding.tvStock.setText("Tổng tồn kho: " + stock + " đôi");
                binding.tvStock.setTextColor(android.graphics.Color.parseColor("#111111"));
                binding.tvStock.setTypeface(null, android.graphics.Typeface.NORMAL);
            }

            String imageUrl = product.getImage();
            if (imageUrl == null || imageUrl.trim().isEmpty()) {
                imageUrl = "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=800&q=80";
            }

            Glide.with(binding.ivProduct.getContext())
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_sneaker_placeholder)
                    .error(R.drawable.ic_sneaker_placeholder)
                    .centerCrop()
                    .into(binding.ivProduct);

            binding.btnUpdateStock.setOnClickListener(v -> showUpdateVariantStockDialog(binding.getRoot().getContext(), product, productRepository));
        }
    }
}
