package com.example.shoestore.model;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Entity(tableName = "products")
public class Product {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private String name;
    private String description;
    private double price;
    private String image;
    private int categoryId;
    private int stock;
    private String sizes; // comma separated: "38,39,40,41,42"
    private String colors; // comma separated: "Đen,Trắng,Đỏ"
    private Map<String, ProductVariant> variants = new HashMap<>();

    public Product() {
    }

    public Product(String name, String description, double price, String image, int categoryId, int stock, String sizes, String colors) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.image = image;
        this.categoryId = categoryId;
        this.stock = stock;
        this.sizes = sizes;
        this.colors = colors;
        initDefaultVariantsIfEmpty();
    }

    public static String removeAccents(String src) {
        if (src == null) return "";
        String nfdNormalizedString = Normalizer.normalize(src, Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
        String result = pattern.matcher(nfdNormalizedString).replaceAll("")
                .replaceAll("đ", "d").replaceAll("Đ", "D");
        return result;
    }

    public static String buildVariantKey(String size, String color) {
        String s = size != null ? size.trim().toLowerCase() : "";
        String c = color != null ? removeAccents(color.trim()).toLowerCase() : "";
        String key = s + "_" + c;
        return key.replaceAll("[.#$\\[\\]/]", "_");
    }

    public void initDefaultVariantsIfEmpty() {
        if ((variants == null || variants.isEmpty()) && sizes != null && colors != null) {
            if (variants == null) variants = new HashMap<>();
            String[] sArr = sizes.split(",");
            String[] cArr = colors.split(",");
            int totalVariants = 0;
            for (String s : sArr) {
                if (!s.trim().isEmpty()) {
                    for (String c : cArr) {
                        if (!c.trim().isEmpty()) {
                            totalVariants++;
                        }
                    }
                }
            }
            if (totalVariants > 0) {
                int baseStock = stock / totalVariants;
                int remainder = stock % totalVariants;
                int count = 0;
                for (String s : sArr) {
                    String sizeTrim = s.trim();
                    if (sizeTrim.isEmpty()) continue;
                    for (String c : cArr) {
                        String colorTrim = c.trim();
                        if (colorTrim.isEmpty()) continue;
                        int vStock = baseStock + (count < remainder ? 1 : 0);
                        String key = buildVariantKey(sizeTrim, colorTrim);
                        variants.put(key, new ProductVariant(sizeTrim, colorTrim, vStock));
                        count++;
                    }
                }
            }
        }
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public int getStock() {
        if (variants != null && !variants.isEmpty()) {
            int total = 0;
            for (ProductVariant v : variants.values()) {
                if (v != null) {
                    total += v.getStock();
                }
            }
            return total;
        }
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public int getStockForVariant(String size, String color) {
        if (variants != null && !variants.isEmpty()) {
            String key = buildVariantKey(size, color);
            ProductVariant v = variants.get(key);
            if (v != null) {
                return v.getStock();
            }
            return 0;
        }
        return stock;
    }

    public int getStockForVariantKey(String key) {
        if (variants != null && !variants.isEmpty()) {
            ProductVariant v = variants.get(key);
            if (v != null) {
                return v.getStock();
            }
            return 0;
        }
        return stock;
    }

    public void setStockForVariant(String size, String color, int newStock) {
        if (variants == null) {
            variants = new HashMap<>();
        }
        String key = buildVariantKey(size, color);
        ProductVariant v = variants.get(key);
        if (v != null) {
            v.setStock(newStock);
        } else {
            variants.put(key, new ProductVariant(size, color, newStock));
        }
        this.stock = getStock();
    }

    public void setStockForVariantKey(String variantKey, int newStock) {
        if (variants == null) {
            variants = new HashMap<>();
        }
        ProductVariant v = variants.get(variantKey);
        if (v != null) {
            v.setStock(newStock);
        } else {
            String[] parts = variantKey.split("_");
            String size = parts.length > 0 ? parts[0] : "";
            String color = parts.length > 1 ? parts[1] : "";
            variants.put(variantKey, new ProductVariant(size, color, newStock));
        }
        this.stock = getStock();
    }

    public String getSizes() { return sizes; }
    public void setSizes(String sizes) { this.sizes = sizes; }
    public String getColors() { return colors; }
    public void setColors(String colors) { this.colors = colors; }

    public Map<String, ProductVariant> getVariants() {
        if (variants == null || variants.isEmpty()) {
            initDefaultVariantsIfEmpty();
        }
        if (variants == null) {
            variants = new HashMap<>();
        }
        return variants;
    }

    public void setVariants(Map<String, ProductVariant> variants) {
        this.variants = variants != null ? variants : new HashMap<>();
        this.stock = getStock();
    }
}
