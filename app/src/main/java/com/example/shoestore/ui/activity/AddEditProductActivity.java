package com.example.shoestore.ui.activity;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.shoestore.R;
import com.example.shoestore.databinding.ActivityAddEditProductBinding;
import com.example.shoestore.model.Category;
import com.example.shoestore.model.Product;
import com.example.shoestore.model.ProductVariant;
import com.example.shoestore.repository.ProductRepository;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AddEditProductActivity extends AppCompatActivity {
    private ActivityAddEditProductBinding binding;
    private ProductRepository productRepository;
    private int productId = -1;
    private Product currentProduct;

    private List<Category> categoryList = new ArrayList<>();
    private int selectedCategoryId = -1;

    private final List<String> sizesList = new ArrayList<>();
    private final List<String> colorsList = new ArrayList<>();
    private final Map<String, Integer> variantStockMap = new HashMap<>();

    private boolean isSaving = false;
    private boolean hasUnsavedChanges = false;

    private final Handler imageHandler = new Handler(Looper.getMainLooper());
    private Runnable imageRunnable;

    private boolean isFormattingPrice = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddEditProductBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Handle WindowInsets for proper Status Bar and Navigation Bar spacing
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        productRepository = new ProductRepository(getApplication());
        productId = getIntent().getIntExtra("PRODUCT_ID", -1);

        setupToolbar();
        setupChangeTracker();
        setupPriceFormatting();
        setupImageDebounce();
        setupSizeAndColorInputs();
        setupQuickFill();
        setupBackHandler();

        if (savedInstanceState != null) {
            restoreInstanceState(savedInstanceState);
        } else if (productId != -1) {
            loadProductData();
        } else {
            // New product defaults
            Collections.addAll(sizesList, "38", "39", "40", "41", "42", "43");
            Collections.addAll(colorsList, "Đen", "Trắng", "Xanh", "Đỏ");
            sortSizes();
            rebuildSizeChips();
            rebuildColorChips();
            generateVariantStockTable();
        }

        observeCategories();

        binding.btnSave.setOnClickListener(v -> saveProduct());
        binding.btnCancel.setOnClickListener(v -> handleBackOrCancel());
    }

    private void setupToolbar() {
        binding.toolbar.setTitle(productId == -1 ? R.string.title_add_product : R.string.title_edit_product);
        binding.toolbar.setNavigationOnClickListener(v -> handleBackOrCancel());
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackOrCancel();
            }
        });
    }

    private void handleBackOrCancel() {
        if (isSaving) return;
        if (hasUnsavedChanges) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.msg_confirm_discard_title)
                    .setMessage(R.string.msg_confirm_discard_body)
                    .setPositiveButton(R.string.btn_discard, (dialog, which) -> finish())
                    .setNegativeButton(R.string.btn_keep_editing, null)
                    .show();
        } else {
            finish();
        }
    }

    private void markAsChanged() {
        hasUnsavedChanges = true;
    }

    private void setupChangeTracker() {
        TextWatcher genericWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { markAsChanged(); }
            @Override public void afterTextChanged(Editable s) {}
        };

        binding.etProductName.addTextChangedListener(genericWatcher);
        binding.etDescription.addTextChangedListener(genericWatcher);
    }

    private void setupPriceFormatting() {
        binding.etPrice.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                markAsChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isFormattingPrice) return;
                isFormattingPrice = true;

                String raw = s.toString().replaceAll("[^0-9]", "");
                if (raw.isEmpty()) {
                    binding.etPrice.setText("");
                } else {
                    try {
                        long val = Long.parseLong(raw);
                        DecimalFormat formatter = new DecimalFormat("#,###");
                        String formatted = formatter.format(val).replace(",", ".");
                        binding.etPrice.setText(formatted);
                        binding.etPrice.setSelection(formatted.length());
                    } catch (NumberFormatException ignored) {}
                }

                isFormattingPrice = false;
            }
        });
    }

    private void setupImageDebounce() {
        binding.etImageUrl.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                markAsChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (imageRunnable != null) {
                    imageHandler.removeCallbacks(imageRunnable);
                }
                imageRunnable = () -> loadImagePreview(s.toString().trim());
                imageHandler.postDelayed(imageRunnable, 500);
            }
        });
    }

    private void loadImagePreview(String url) {
        if (url.isEmpty()) {
            binding.ivImagePreview.setImageResource(R.drawable.ic_sneaker_placeholder);
            binding.tvImageError.setVisibility(View.GONE);
            return;
        }

        Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_sneaker_placeholder)
                .error(R.drawable.ic_sneaker_placeholder)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
                        binding.tvImageError.setVisibility(View.VISIBLE);
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
                        binding.tvImageError.setVisibility(View.GONE);
                        return false;
                    }
                })
                .into(binding.ivImagePreview);
    }

    private void observeCategories() {
        productRepository.getAllCategories().observe(this, categories -> {
            if (categories != null && !categories.isEmpty()) {
                categoryList = categories;
                List<String> names = new ArrayList<>();
                for (Category c : categories) names.add(c.getName());
                ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, names);
                binding.etCategoryAutoComplete.setAdapter(adapter);

                binding.etCategoryAutoComplete.setOnItemClickListener((parent, view, position, id) -> {
                    if (position >= 0 && position < categoryList.size()) {
                        selectedCategoryId = categoryList.get(position).getId();
                        binding.layoutCategory.setError(null);
                        markAsChanged();
                    }
                });

                if (selectedCategoryId > 0) {
                    setSelectedCategoryInDropdown(selectedCategoryId);
                } else if (currentProduct != null) {
                    selectedCategoryId = currentProduct.getCategoryId();
                    setSelectedCategoryInDropdown(selectedCategoryId);
                }
            }
        });
    }

    private void setSelectedCategoryInDropdown(int catId) {
        for (int i = 0; i < categoryList.size(); i++) {
            if (categoryList.get(i).getId() == catId) {
                binding.etCategoryAutoComplete.setText(categoryList.get(i).getName(), false);
                break;
            }
        }
    }

    private void loadProductData() {
        productRepository.getProductById(productId).observe(this, product -> {
            if (product != null && currentProduct == null) {
                currentProduct = product;
                populateFields(product);
            }
        });
    }

    private void populateFields(Product product) {
        binding.etProductName.setText(product.getName());
        binding.etDescription.setText(product.getDescription());

        long priceLong = (long) product.getPrice();
        DecimalFormat formatter = new DecimalFormat("#,###");
        binding.etPrice.setText(formatter.format(priceLong).replace(",", "."));

        binding.etImageUrl.setText(product.getImage());
        loadImagePreview(product.getImage());

        selectedCategoryId = product.getCategoryId();
        setSelectedCategoryInDropdown(selectedCategoryId);

        sizesList.clear();
        if (product.getSizes() != null && !product.getSizes().isEmpty()) {
            for (String s : product.getSizes().split(",")) {
                String st = s.trim();
                if (!st.isEmpty() && !sizesList.contains(st)) sizesList.add(st);
            }
        }

        colorsList.clear();
        if (product.getColors() != null && !product.getColors().isEmpty()) {
            for (String c : product.getColors().split(",")) {
                String ct = c.trim();
                if (!ct.isEmpty() && !colorsList.contains(ct)) colorsList.add(ct);
            }
        }

        variantStockMap.clear();
        if (product.getVariants() != null) {
            for (Map.Entry<String, ProductVariant> entry : product.getVariants().entrySet()) {
                if (entry.getValue() != null) {
                    variantStockMap.put(entry.getKey(), entry.getValue().getStock());
                }
            }
        }

        sortSizes();
        rebuildSizeChips();
        rebuildColorChips();
        generateVariantStockTable();

        hasUnsavedChanges = false;
    }

    private void setupSizeAndColorInputs() {
        binding.btnAddSize.setOnClickListener(v -> {
            String input = binding.etAddSize.getText() != null ? binding.etAddSize.getText().toString() : "";
            addSize(input);
            binding.etAddSize.setText("");
        });

        binding.btnAddColor.setOnClickListener(v -> {
            String input = binding.etAddColor.getText() != null ? binding.etAddColor.getText().toString() : "";
            addColor(input);
            binding.etAddColor.setText("");
        });
    }

    private void addSize(String sizeInput) {
        if (sizeInput == null) return;
        String trimmed = sizeInput.trim();
        if (trimmed.isEmpty()) return;

        for (String existing : sizesList) {
            if (existing.equalsIgnoreCase(trimmed)) {
                Toast.makeText(this, "Kích thước \"" + trimmed + "\" đã tồn tại", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        sizesList.add(trimmed);
        sortSizes();
        rebuildSizeChips();
        generateVariantStockTable();
        markAsChanged();
    }

    private void removeSize(String sizeStr) {
        int stockSum = 0;
        for (String c : colorsList) {
            String key = Product.buildVariantKey(sizeStr, c);
            Integer val = variantStockMap.get(key);
            if (val != null) stockSum += val;
        }

        if (stockSum > 0) {
            int finalStockSum = stockSum;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.msg_confirm_delete_size_title)
                    .setMessage("Kích thước \"" + sizeStr + "\" đang có " + finalStockSum + " sản phẩm tồn kho. Bạn có chắc chắn muốn xóa?")
                    .setPositiveButton("Xóa", (dialog, which) -> executeRemoveSize(sizeStr))
                    .setNegativeButton(R.string.btn_cancel, null)
                    .show();
        } else {
            executeRemoveSize(sizeStr);
        }
    }

    private void executeRemoveSize(String sizeStr) {
        sizesList.remove(sizeStr);
        rebuildSizeChips();
        generateVariantStockTable();
        markAsChanged();
    }

    private void addColor(String colorInput) {
        if (colorInput == null) return;
        String trimmed = colorInput.trim();
        if (trimmed.isEmpty()) return;

        for (String existing : colorsList) {
            if (existing.equalsIgnoreCase(trimmed)) {
                Toast.makeText(this, "Màu sắc \"" + trimmed + "\" đã tồn tại", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        colorsList.add(trimmed);
        rebuildColorChips();
        generateVariantStockTable();
        markAsChanged();
    }

    private void removeColor(String colorStr) {
        int stockSum = 0;
        for (String s : sizesList) {
            String key = Product.buildVariantKey(s, colorStr);
            Integer val = variantStockMap.get(key);
            if (val != null) stockSum += val;
        }

        if (stockSum > 0) {
            int finalStockSum = stockSum;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.msg_confirm_delete_color_title)
                    .setMessage("Màu sắc \"" + colorStr + "\" đang có " + finalStockSum + " sản phẩm tồn kho. Bạn có chắc chắn muốn xóa?")
                    .setPositiveButton("Xóa", (dialog, which) -> executeRemoveColor(colorStr))
                    .setNegativeButton(R.string.btn_cancel, null)
                    .show();
        } else {
            executeRemoveColor(colorStr);
        }
    }

    private void executeRemoveColor(String colorStr) {
        colorsList.remove(colorStr);
        rebuildColorChips();
        generateVariantStockTable();
        markAsChanged();
    }

    private void sortSizes() {
        Collections.sort(sizesList, (s1, s2) -> {
            try {
                int n1 = Integer.parseInt(s1);
                int n2 = Integer.parseInt(s2);
                return Integer.compare(n1, n2);
            } catch (NumberFormatException e) {
                return s1.compareToIgnoreCase(s2);
            }
        });
    }

    private void rebuildSizeChips() {
        binding.cgSizes.removeAllViews();
        for (String sz : sizesList) {
            Chip chip = new Chip(this);
            chip.setText(sz);
            chip.setCloseIconVisible(true);
            chip.setChipBackgroundColorResource(R.color.chip_selected_bg);
            chip.setTextColor(ContextCompat.getColor(this, R.color.white));
            chip.setCloseIconTintResource(R.color.white);
            chip.setOnCloseIconClickListener(v -> removeSize(sz));
            binding.cgSizes.addView(chip);
        }
    }

    private void rebuildColorChips() {
        binding.cgColors.removeAllViews();
        for (String cl : colorsList) {
            Chip chip = new Chip(this);
            chip.setText(cl);
            chip.setCloseIconVisible(true);
            chip.setChipBackgroundColorResource(R.color.chip_selected_bg);
            chip.setTextColor(ContextCompat.getColor(this, R.color.white));
            chip.setCloseIconTintResource(R.color.white);
            chip.setOnCloseIconClickListener(v -> removeColor(cl));
            binding.cgColors.addView(chip);
        }
    }

    private void setupQuickFill() {
        updateQuickFillTargetDropdown();

        binding.btnApplyQuickFill.setOnClickListener(v -> {
            String quickFillStr = binding.etQuickFill.getText() != null ? binding.etQuickFill.getText().toString().trim() : "";
            if (quickFillStr.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập số lượng ở ô Điền nhanh", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                int fillVal = Integer.parseInt(quickFillStr);
                if (fillVal < 0) {
                    Toast.makeText(this, R.string.msg_error_invalid_stock, Toast.LENGTH_SHORT).show();
                    return;
                }

                String target = binding.etQuickFillTarget.getText() != null ? binding.etQuickFillTarget.getText().toString().trim() : "";

                if (target.isEmpty() || target.equals(getString(R.string.target_all_cells))) {
                    for (String s : sizesList) {
                        for (String c : colorsList) {
                            String key = Product.buildVariantKey(s, c);
                            variantStockMap.put(key, fillVal);
                        }
                    }
                } else if (target.startsWith("Size ")) {
                    String targetSize = target.substring(5).trim();
                    for (String c : colorsList) {
                        String key = Product.buildVariantKey(targetSize, c);
                        variantStockMap.put(key, fillVal);
                    }
                } else if (target.startsWith("Màu ")) {
                    String targetColor = target.substring(4).trim();
                    for (String s : sizesList) {
                        String key = Product.buildVariantKey(s, targetColor);
                        variantStockMap.put(key, fillVal);
                    }
                }

                generateVariantStockTable();
                markAsChanged();
                Toast.makeText(this, "Đã áp dụng số lượng điền nhanh", Toast.LENGTH_SHORT).show();

            } catch (NumberFormatException e) {
                Toast.makeText(this, "Số lượng không hợp lệ", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateQuickFillTargetDropdown() {
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.target_all_cells));

        for (String s : sizesList) {
            options.add("Size " + s);
        }
        for (String c : colorsList) {
            options.add("Màu " + c);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, options);
        binding.etQuickFillTarget.setAdapter(adapter);
        if (binding.etQuickFillTarget.getText().toString().isEmpty()) {
            binding.etQuickFillTarget.setText(getString(R.string.target_all_cells), false);
        }
    }

    private void updateTotalStockSummary() {
        int totalSum = 0;
        for (String s : sizesList) {
            for (String c : colorsList) {
                String key = Product.buildVariantKey(s, c);
                Integer val = variantStockMap.get(key);
                if (val != null) {
                    totalSum += val;
                }
            }
        }
        binding.tvTotalStockSummary.setText(getString(R.string.badge_total_stock, totalSum));
    }

    private void generateVariantStockTable() {
        binding.containerVariantStock.removeAllViews();
        updateQuickFillTargetDropdown();

        if (sizesList.isEmpty() || colorsList.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText(R.string.msg_error_no_sizes_colors_table);
            tvEmpty.setTextColor(0xFF94A3B8);
            tvEmpty.setPadding(16, 16, 16, 16);
            binding.containerVariantStock.addView(tvEmpty);
            updateTotalStockSummary();
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int padding4 = (int) (4 * density);
        int padding2 = (int) (2 * density);
        int fixedColWidth = (int) (64 * density);
        int cellWidth = (int) (52 * density);
        int rowMinHeight = (int) (40 * density);
        int headerMinHeight = (int) (36 * density);
        int cellHeight = (int) (34 * density);

        // Root horizontal layout containing fixed left column + scrollable right table
        LinearLayout tableRootLayout = new LinearLayout(this);
        tableRootLayout.setOrientation(LinearLayout.HORIZONTAL);
        tableRootLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // Fixed Left Table (Size column)
        TableLayout leftFixedTable = new TableLayout(this);

        // Header corner cell
        TableRow leftHeaderRow = new TableRow(this);
        leftHeaderRow.setBackgroundColor(0xFFF1F5F9);
        leftHeaderRow.setMinimumHeight(headerMinHeight);

        TextView tvCornerHeader = new TextView(this);
        tvCornerHeader.setText(R.string.table_header_size_color);
        tvCornerHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCornerHeader.setTextSize(11);
        tvCornerHeader.setTextColor(0xFF334155);
        tvCornerHeader.setGravity(Gravity.CENTER);
        tvCornerHeader.setPadding(padding2, padding4, padding2, padding4);

        TableRow.LayoutParams cornerParams = new TableRow.LayoutParams(fixedColWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        tvCornerHeader.setLayoutParams(cornerParams);
        leftHeaderRow.addView(tvCornerHeader);
        leftFixedTable.addView(leftHeaderRow);

        // Size headers in left column
        for (String size : sizesList) {
            TableRow leftDataRow = new TableRow(this);
            leftDataRow.setMinimumHeight(rowMinHeight);
            leftDataRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvSizeHeader = new TextView(this);
            tvSizeHeader.setText(size);
            tvSizeHeader.setTypeface(null, android.graphics.Typeface.BOLD);
            tvSizeHeader.setTextSize(12);
            tvSizeHeader.setTextColor(0xFF334155);
            tvSizeHeader.setGravity(Gravity.CENTER);
            tvSizeHeader.setPadding(padding4, padding4, padding4, padding4);
            tvSizeHeader.setBackgroundColor(0xFFF8FAFC);

            TableRow.LayoutParams sizeParams = new TableRow.LayoutParams(fixedColWidth, ViewGroup.LayoutParams.MATCH_PARENT);
            tvSizeHeader.setLayoutParams(sizeParams);

            leftDataRow.addView(tvSizeHeader);
            leftFixedTable.addView(leftDataRow);
        }

        tableRootLayout.addView(leftFixedTable);

        // Vertical Divider line between fixed column and scrollable data
        View divider = new View(this);
        divider.setLayoutParams(new LinearLayout.LayoutParams((int) (1 * density), ViewGroup.LayoutParams.MATCH_PARENT));
        divider.setBackgroundColor(0xFFCBD5E1);
        tableRootLayout.addView(divider);

        // Scrollable Right Table (Colors & Stock input cells)
        HorizontalScrollView rightScrollView = new HorizontalScrollView(this);
        TableLayout rightTable = new TableLayout(this);

        // Color Header Row
        TableRow rightHeaderRow = new TableRow(this);
        rightHeaderRow.setBackgroundColor(0xFFF1F5F9);
        rightHeaderRow.setMinimumHeight(headerMinHeight);

        for (String color : colorsList) {
            TextView tvColorHeader = new TextView(this);
            tvColorHeader.setText(color);
            tvColorHeader.setTypeface(null, android.graphics.Typeface.BOLD);
            tvColorHeader.setTextSize(12);
            tvColorHeader.setTextColor(0xFF334155);
            tvColorHeader.setGravity(Gravity.CENTER);
            tvColorHeader.setPadding(padding4, padding4, padding4, padding4);

            TableRow.LayoutParams colParams = new TableRow.LayoutParams(cellWidth, ViewGroup.LayoutParams.MATCH_PARENT);
            tvColorHeader.setLayoutParams(colParams);
            rightHeaderRow.addView(tvColorHeader);
        }

        rightTable.addView(rightHeaderRow);

        // Data Rows (Input Cells)
        for (String size : sizesList) {
            TableRow dataRow = new TableRow(this);
            dataRow.setMinimumHeight(rowMinHeight);
            dataRow.setGravity(Gravity.CENTER_VERTICAL);

            for (String color : colorsList) {
                String key = Product.buildVariantKey(size, color);

                int stockVal = 0;
                Integer cachedVal = variantStockMap.get(key);
                if (variantStockMap.containsKey(key) && cachedVal != null) {
                    stockVal = cachedVal;
                } else if (currentProduct != null && currentProduct.getVariants() != null && currentProduct.getVariants().containsKey(key)) {
                    stockVal = currentProduct.getStockForVariantKey(key);
                    variantStockMap.put(key, stockVal);
                } else {
                    variantStockMap.put(key, 0);
                }

                EditText etInput = new EditText(this);
                etInput.setText(String.valueOf(stockVal));
                etInput.setInputType(InputType.TYPE_CLASS_NUMBER);
                etInput.setGravity(Gravity.CENTER);
                etInput.setTextSize(13);
                etInput.setSelectAllOnFocus(true);
                etInput.setPadding(padding2, padding2, padding2, padding2);

                if (stockVal == 0) {
                    etInput.setBackgroundResource(R.drawable.bg_stock_cell_zero);
                } else {
                    etInput.setBackgroundResource(R.drawable.bg_stock_cell_normal);
                }

                TableRow.LayoutParams cellParams = new TableRow.LayoutParams(cellWidth, cellHeight);
                cellParams.setMargins(padding2, padding2, padding2, padding2);
                etInput.setLayoutParams(cellParams);

                etInput.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence s, int start, int before, int count) { markAsChanged(); }

                    @Override
                    public void afterTextChanged(Editable s) {
                        String str = s.toString().trim();
                        int val = 0;
                        if (!str.isEmpty()) {
                            try {
                                val = Integer.parseInt(str);
                            } catch (NumberFormatException ignored) {}
                        }

                        variantStockMap.put(key, val);

                        if (val == 0) {
                            etInput.setBackgroundResource(R.drawable.bg_stock_cell_zero);
                        } else {
                            etInput.setBackgroundResource(R.drawable.bg_stock_cell_normal);
                        }

                        updateTotalStockSummary();
                    }
                });

                dataRow.addView(etInput);
            }

            rightTable.addView(dataRow);
        }

        rightScrollView.addView(rightTable);
        tableRootLayout.addView(rightScrollView);

        binding.containerVariantStock.addView(tableRootLayout);
        updateTotalStockSummary();
    }

    private void saveProduct() {
        if (isSaving) return;

        String name = binding.etProductName.getText() != null ? binding.etProductName.getText().toString().trim() : "";
        String desc = binding.etDescription.getText() != null ? binding.etDescription.getText().toString().trim() : "";
        String rawPriceStr = binding.etPrice.getText() != null ? binding.etPrice.getText().toString().replaceAll("[^0-9]", "") : "";
        String imageUrl = binding.etImageUrl.getText() != null ? binding.etImageUrl.getText().toString().trim() : "";

        // Validate Name
        if (name.isEmpty()) {
            binding.layoutProductName.setError(getString(R.string.msg_error_name_empty));
            scrollToView(binding.layoutProductName);
            return;
        } else {
            binding.layoutProductName.setError(null);
        }

        // Validate Price
        long priceVal = 0;
        if (rawPriceStr.isEmpty()) {
            binding.layoutPrice.setError(getString(R.string.msg_error_price_invalid));
            scrollToView(binding.layoutPrice);
            return;
        } else {
            try {
                priceVal = Long.parseLong(rawPriceStr);
                if (priceVal <= 0) {
                    binding.layoutPrice.setError(getString(R.string.msg_error_price_invalid));
                    scrollToView(binding.layoutPrice);
                    return;
                }
            } catch (NumberFormatException e) {
                binding.layoutPrice.setError(getString(R.string.msg_error_price_invalid));
                scrollToView(binding.layoutPrice);
                return;
            }
        }
        binding.layoutPrice.setError(null);

        // Validate Category
        if (selectedCategoryId <= 0) {
            binding.layoutCategory.setError(getString(R.string.msg_error_category_empty));
            scrollToView(binding.layoutCategory);
            return;
        } else {
            binding.layoutCategory.setError(null);
        }

        // Validate Sizes & Colors
        if (sizesList.isEmpty()) {
            showSnackbar(getString(R.string.msg_error_no_sizes));
            scrollToView(binding.cgSizes);
            return;
        }

        if (colorsList.isEmpty()) {
            showSnackbar(getString(R.string.msg_error_no_colors));
            scrollToView(binding.cgColors);
            return;
        }

        double price = (double) priceVal;
        String sizesStr = TextUtils.join(",", sizesList);
        String colorsStr = TextUtils.join(",", colorsList);

        Map<String, ProductVariant> variantsMap = new HashMap<>();
        int totalStock = 0;

        for (String s : sizesList) {
            for (String c : colorsList) {
                String key = Product.buildVariantKey(s, c);
                int vStock = variantStockMap.containsKey(key) && variantStockMap.get(key) != null ? variantStockMap.get(key) : 0;
                if (vStock < 0) vStock = 0;
                variantsMap.put(key, new ProductVariant(s, c, vStock));
                totalStock += vStock;
            }
        }

        setSavingState(true);

        try {
            if (productId == -1) {
                Product newProduct = new Product(name, desc, price, imageUrl, selectedCategoryId, totalStock, sizesStr, colorsStr);
                newProduct.setVariants(variantsMap);
                productRepository.insertProduct(newProduct);
            } else {
                currentProduct.setName(name);
                currentProduct.setDescription(desc);
                currentProduct.setPrice(price);
                currentProduct.setImage(imageUrl);
                currentProduct.setCategoryId(selectedCategoryId);
                currentProduct.setSizes(sizesStr);
                currentProduct.setColors(colorsStr);
                currentProduct.setVariants(variantsMap);
                currentProduct.setStock(totalStock);
                productRepository.updateProduct(currentProduct);
            }

            hasUnsavedChanges = false;
            Toast.makeText(this, R.string.msg_save_success, Toast.LENGTH_SHORT).show();
            finish();

        } catch (Exception e) {
            setSavingState(false);
            Snackbar.make(binding.getRoot(), R.string.msg_save_error, Snackbar.LENGTH_INDEFINITE)
                    .setAction(R.string.btn_retry, v -> saveProduct())
                    .show();
        }
    }

    private void setSavingState(boolean saving) {
        this.isSaving = saving;
        binding.progressIndicator.setVisibility(saving ? View.VISIBLE : View.GONE);
        binding.btnSave.setEnabled(!saving);
        binding.btnCancel.setEnabled(!saving);
    }

    private void showSnackbar(String message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
    }

    private void scrollToView(View view) {
        binding.scrollView.post(() -> binding.scrollView.smoothScrollTo(0, view.getTop()));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("PRODUCT_ID", productId);
        outState.putInt("SELECTED_CATEGORY_ID", selectedCategoryId);
        outState.putStringArrayList("SIZES_LIST", new ArrayList<>(sizesList));
        outState.putStringArrayList("COLORS_LIST", new ArrayList<>(colorsList));

        ArrayList<String> keys = new ArrayList<>(variantStockMap.keySet());
        ArrayList<Integer> values = new ArrayList<>();
        for (String k : keys) {
            values.add(variantStockMap.get(k));
        }
        outState.putStringArrayList("VARIANT_KEYS", keys);
        outState.putIntegerArrayList("VARIANT_VALUES", values);

        outState.putBoolean("HAS_UNSAVED_CHANGES", hasUnsavedChanges);
    }

    private void restoreInstanceState(Bundle savedInstanceState) {
        productId = savedInstanceState.getInt("PRODUCT_ID", -1);
        selectedCategoryId = savedInstanceState.getInt("SELECTED_CATEGORY_ID", -1);

        ArrayList<String> savedSizes = savedInstanceState.getStringArrayList("SIZES_LIST");
        if (savedSizes != null) {
            sizesList.clear();
            sizesList.addAll(savedSizes);
        }

        ArrayList<String> savedColors = savedInstanceState.getStringArrayList("COLORS_LIST");
        if (savedColors != null) {
            colorsList.clear();
            colorsList.addAll(savedColors);
        }

        ArrayList<String> keys = savedInstanceState.getStringArrayList("VARIANT_KEYS");
        ArrayList<Integer> values = savedInstanceState.getIntegerArrayList("VARIANT_VALUES");

        variantStockMap.clear();
        if (keys != null && values != null && keys.size() == values.size()) {
            for (int i = 0; i < keys.size(); i++) {
                variantStockMap.put(keys.get(i), values.get(i));
            }
        }

        hasUnsavedChanges = savedInstanceState.getBoolean("HAS_UNSAVED_CHANGES", false);

        rebuildSizeChips();
        rebuildColorChips();
        generateVariantStockTable();
    }
}
