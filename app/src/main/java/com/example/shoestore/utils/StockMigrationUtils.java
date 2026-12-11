package com.example.shoestore.utils;

import android.util.Log;

import com.example.shoestore.model.Product;
import com.example.shoestore.model.ProductVariant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility cho việc chuyển đổi dữ liệu tồn kho cũ (trường stock đơn lẻ) sang biến thể (variants: size + màu).
 *
 * PHƯƠNG PHÁP CHIA TỒN KHO:
 * 1. Đọc các kích thước (sizes) và màu sắc (colors) của sản phẩm.
 * 2. Tính tổng số biến thể N = (số kích thước) × (số màu).
 * 3. Chia đều tồn kho chung legacyStock cho N biến thể:
 *    - Mỗi biến thể nhận cơ sở baseStock = legacyStock / N.
 *    - Số dư remainder = legacyStock % N được cộng lần lượt (+1) cho remainder biến thể đầu tiên.
 * 4. Đảm bảo tổng số lượng tồn kho của tất cả các biến thể vừa tạo bằng đúng số lượng tồn kho chung ban đầu.
 *
 * LƯU Ý BẢO MẬT & DỮ LIỆU:
 * - Hàm này KHÔNG tự động ghi đè hoặc xóa dữ liệu trực tiếp lên Firebase thật.
 * - Chỉ biến đổi cấu trúc dữ liệu trong bộ nhớ hoặc dùng cho môi trường kiểm thử/migration có kiểm soát.
 */
public class StockMigrationUtils {
    private static final String TAG = "StockMigrationUtils";

    /**
     * Chuyển đổi danh sách sản phẩm cũ sang dữ liệu có biến thể variants.
     *
     * @param legacyProducts Danh sách sản phẩm cũ
     * @return Danh sách sản phẩm đã được tạo biến thể variants
     */
    public static List<Product> migrateLegacyProductsToVariants(List<Product> legacyProducts) {
        List<Product> migratedProducts = new ArrayList<>();

        if (legacyProducts == null || legacyProducts.isEmpty()) {
            Log.d(TAG, "Danh sách sản phẩm trống, không cần chuyển đổi.");
            return migratedProducts;
        }

        for (Product product : legacyProducts) {
            if (product == null) continue;

            // Nếu sản phẩm đã có biến thể variants thì giữ nguyên
            if (product.getVariants() != null && !product.getVariants().isEmpty()) {
                migratedProducts.add(product);
                continue;
            }

            int legacyStock = product.getStock();
            String sizesStr = product.getSizes() != null ? product.getSizes().trim() : "";
            String colorsStr = product.getColors() != null ? product.getColors().trim() : "";

            String[] sizes = !sizesStr.isEmpty() ? sizesStr.split(",") : new String[]{"FreeSize"};
            String[] colors = !colorsStr.isEmpty() ? colorsStr.split(",") : new String[]{"Tiêu chuẩn"};

            List<String> validSizes = new ArrayList<>();
            for (String s : sizes) {
                if (!s.trim().isEmpty()) validSizes.add(s.trim());
            }

            List<String> validColors = new ArrayList<>();
            for (String c : colors) {
                if (!c.trim().isEmpty()) validColors.add(c.trim());
            }

            int totalVariants = validSizes.size() * validColors.size();
            Map<String, ProductVariant> variantMap = new HashMap<>();

            if (totalVariants > 0) {
                int baseStock = legacyStock / totalVariants;
                int remainder = legacyStock % totalVariants;
                int index = 0;

                for (String size : validSizes) {
                    for (String color : validColors) {
                        int variantStock = baseStock + (index < remainder ? 1 : 0);
                        String variantKey = Product.buildVariantKey(size, color);
                        variantMap.put(variantKey, new ProductVariant(size, color, variantStock));
                        index++;
                    }
                }
            }

            product.setVariants(variantMap);
            product.setStock(product.getStock()); // Re-calculate total stock from variants
            migratedProducts.add(product);

            Log.i(TAG, "Đã chuyển đổi sản phẩm ID=" + product.getId() + " (" + product.getName()
                    + "): Tồn kho cũ = " + legacyStock + " -> " + variantMap.size() + " biến thể.");
        }

        return migratedProducts;
    }
}
