package com.example.shoestore.ui.activity;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Html;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ActivityStatisticsBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.model.Product;
import com.example.shoestore.model.RevenueByDate;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.ProductRepository;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StatisticsActivity extends AppCompatActivity {
    private ActivityStatisticsBinding binding;
    private OrderRepository orderRepository;
    private ProductRepository productRepository;

    private enum ChartMode { DAILY, MONTHLY, YEARLY }
    private ChartMode currentMode = ChartMode.DAILY;

    private List<RevenueByDate> dailyData = new ArrayList<>();
    private List<RevenueByDate> monthlyData = new ArrayList<>();
    private List<RevenueByDate> yearlyData = new ArrayList<>();

    private List<Order> cachedOrders = new ArrayList<>();
    private List<OrderDetail> cachedOrderDetails = new ArrayList<>();
    private List<Product> cachedProducts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityStatisticsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        binding.btnBack.setOnClickListener(v -> finish());

        orderRepository = new OrderRepository(getApplication());
        productRepository = new ProductRepository(getApplication());

        setupToggleChips();

        // 1. Total Completed Orders Count
        orderRepository.getTotalOrdersCount().observe(this, count -> {
            int total = count != null ? count : 0;
            DecimalFormat fmt = new DecimalFormat("#,###");
            binding.tvTotalOrders.setText(fmt.format(total));
        });

        // 2. Net Revenue & Observe Orders for Top Selling
        orderRepository.getAllOrders().observe(this, orders -> {
            cachedOrders = orders != null ? orders : new ArrayList<>();
            double netRevenue = 0.0;
            int returnCount = 0;

            for (Order o : cachedOrders) {
                String st = o.getStatus() != null ? o.getStatus() : "";
                if ("Đã hoàn thành".equalsIgnoreCase(st)) {
                    netRevenue += o.getTotalAmount();
                }
                if (st.contains("trả hàng") || st.contains("hoàn tiền") || st.contains("Từ chối")) {
                    returnCount++;
                }
            }

            DecimalFormat fmt = new DecimalFormat("#,###");
            binding.tvTotalRevenue.setText(fmt.format(netRevenue).replace(',', '.') + "đ");
            binding.tvReturnOrdersCount.setText(String.valueOf(returnCount));

            calculateTopSellingProducts();
        });

        // Observe OrderDetails for Top Selling
        orderRepository.getAllOrderDetails().observe(this, details -> {
            cachedOrderDetails = details != null ? details : new ArrayList<>();
            calculateTopSellingProducts();
        });

        // 3. Products & Low Stock Warnings & Top Selling
        productRepository.getAllProducts().observe(this, products -> {
            cachedProducts = products != null ? products : new ArrayList<>();
            int lowStockCount = 0;
            StringBuilder warningBuilder = new StringBuilder();

            for (Product p : cachedProducts) {
                if (p.getStock() <= ProductRepository.LOW_STOCK_THRESHOLD) {
                    lowStockCount++;
                    warningBuilder.append("• ").append(p.getName()).append(" · còn ").append(p.getStock()).append(" đôi\n");
                }
            }

            binding.tvLowStockCount.setText(String.valueOf(lowStockCount));
            if (lowStockCount > 0) {
                binding.tvLowStockWarningDetails.setText(warningBuilder.toString().trim());
            } else {
                binding.tvLowStockWarningDetails.setText("Không có sản phẩm nào sắp hết hàng.");
            }

            calculateTopSellingProducts();
        });

        // 4. Revenue Chart Data
        orderRepository.getDailyRevenue().observe(this, data -> {
            dailyData = data != null ? data : new ArrayList<>();
            if (currentMode == ChartMode.DAILY) {
                binding.barChartView.setData(dailyData);
                populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, dailyData, ChartMode.DAILY);
            }
        });

        orderRepository.getMonthlyRevenue().observe(this, data -> {
            monthlyData = data != null ? data : new ArrayList<>();
            if (currentMode == ChartMode.MONTHLY) {
                binding.barChartView.setData(monthlyData);
                populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, monthlyData, ChartMode.MONTHLY);
            }
        });

        orderRepository.getYearlyRevenue().observe(this, data -> {
            yearlyData = data != null ? data : new ArrayList<>();
            if (currentMode == ChartMode.YEARLY) {
                binding.barChartView.setData(yearlyData);
                populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, yearlyData, ChartMode.YEARLY);
            }
        });
    }

    private void calculateTopSellingProducts() {
        if (cachedOrders.isEmpty() || cachedProducts.isEmpty()) {
            displayTopSelling(new ArrayList<>());
            return;
        }

        // Set of completed order IDs
        Set<Integer> completedOrderIds = new HashSet<>();
        for (Order o : cachedOrders) {
            String st = o.getStatus() != null ? o.getStatus() : "";
            if ("Đã hoàn thành".equalsIgnoreCase(st)) {
                String note = o.getNote() != null ? o.getNote() : "";
                if (!note.contains("hoàn tiền") && !note.contains("Trả hàng")) {
                    completedOrderIds.add(o.getId());
                }
            }
        }

        // Aggregate sales per product
        Map<Integer, Integer> productSalesMap = new HashMap<>();
        for (OrderDetail detail : cachedOrderDetails) {
            if (completedOrderIds.contains(detail.getOrderId())) {
                int pId = detail.getProductId();
                int qty = detail.getQuantity();
                productSalesMap.put(pId, productSalesMap.getOrDefault(pId, 0) + qty);
            }
        }

        // Map product ID to Product model
        Map<Integer, Product> productMap = new HashMap<>();
        for (Product p : cachedProducts) {
            productMap.put(p.getId(), p);
        }

        List<ProductSales> salesList = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : productSalesMap.entrySet()) {
            Product p = productMap.get(entry.getKey());
            if (p != null && entry.getValue() > 0) {
                salesList.add(new ProductSales(p.getName(), entry.getValue()));
            }
        }

        // Sort descending by sales count, then A-Z by name
        Collections.sort(salesList, (o1, o2) -> {
            int comp = Integer.compare(o2.salesCount, o1.salesCount);
            if (comp != 0) return comp;
            return o1.productName.compareToIgnoreCase(o2.productName);
        });

        displayTopSelling(salesList);
    }

    private void displayTopSelling(List<ProductSales> topList) {
        View layoutTop1 = (View) binding.tvTop1Name.getParent();
        View layoutTop2 = (View) binding.tvTop2Name.getParent();
        View layoutTop3 = (View) binding.tvTop3Name.getParent();

        if (topList.isEmpty()) {
            binding.tvTop1Name.setText("Chưa có dữ liệu bán hàng");
            binding.tvTop1Name.setTextColor(Color.parseColor("#8A8A8E"));
            binding.tvTop1Count.setVisibility(View.GONE);
            if (binding.progressTop1 != null) binding.progressTop1.setVisibility(View.GONE);
            if (layoutTop1 != null) layoutTop1.setVisibility(View.VISIBLE);
            if (layoutTop2 != null) layoutTop2.setVisibility(View.GONE);
            if (layoutTop3 != null) layoutTop3.setVisibility(View.GONE);
            return;
        }

        binding.tvTop1Name.setTextColor(Color.parseColor("#1C1C1E"));

        int maxSales = topList.get(0).salesCount > 0 ? topList.get(0).salesCount : 1;

        // Rank 1
        if (topList.size() >= 1) {
            ProductSales item1 = topList.get(0);
            String formattedName = "<font color='#E5192C'><b>1. </b></font>" + item1.productName;
            binding.tvTop1Name.setText(Html.fromHtml(formattedName, Html.FROM_HTML_MODE_LEGACY));
            binding.tvTop1Count.setText(item1.salesCount + " đã bán");
            binding.tvTop1Count.setVisibility(View.VISIBLE);
            if (binding.progressTop1 != null) {
                binding.progressTop1.setProgress((int) ((item1.salesCount * 100.0) / maxSales));
                binding.progressTop1.setVisibility(View.VISIBLE);
            }
            if (layoutTop1 != null) layoutTop1.setVisibility(View.VISIBLE);
        }

        // Rank 2
        if (topList.size() >= 2) {
            ProductSales item2 = topList.get(1);
            String formattedName = "<font color='#E5192C'><b>2. </b></font>" + item2.productName;
            binding.tvTop2Name.setText(Html.fromHtml(formattedName, Html.FROM_HTML_MODE_LEGACY));
            binding.tvTop2Count.setText(item2.salesCount + " đã bán");
            if (binding.progressTop2 != null) {
                binding.progressTop2.setProgress((int) ((item2.salesCount * 100.0) / maxSales));
                binding.progressTop2.setVisibility(View.VISIBLE);
            }
            if (layoutTop2 != null) layoutTop2.setVisibility(View.VISIBLE);
        } else {
            if (layoutTop2 != null) layoutTop2.setVisibility(View.GONE);
        }

        // Rank 3
        if (topList.size() >= 3) {
            ProductSales item3 = topList.get(2);
            String formattedName = "<font color='#E5192C'><b>3. </b></font>" + item3.productName;
            binding.tvTop3Name.setText(Html.fromHtml(formattedName, Html.FROM_HTML_MODE_LEGACY));
            binding.tvTop3Count.setText(item3.salesCount + " đã bán");
            if (binding.progressTop3 != null) {
                binding.progressTop3.setProgress((int) ((item3.salesCount * 100.0) / maxSales));
                binding.progressTop3.setVisibility(View.VISIBLE);
            }
            if (layoutTop3 != null) layoutTop3.setVisibility(View.VISIBLE);
        } else {
            if (layoutTop3 != null) layoutTop3.setVisibility(View.GONE);
        }
    }

    private void setupToggleChips() {
        binding.btnDaily.setOnClickListener(v -> {
            currentMode = ChartMode.DAILY;
            setChipSelected(binding.btnDaily, true);
            setChipSelected(binding.btnMonthly, false);
            setChipSelected(binding.btnYearly, false);
            binding.barChartView.setData(dailyData);
            populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, dailyData, ChartMode.DAILY);
        });

        binding.btnMonthly.setOnClickListener(v -> {
            currentMode = ChartMode.MONTHLY;
            setChipSelected(binding.btnDaily, false);
            setChipSelected(binding.btnMonthly, true);
            setChipSelected(binding.btnYearly, false);
            binding.barChartView.setData(monthlyData);
            populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, monthlyData, ChartMode.MONTHLY);
        });

        binding.btnYearly.setOnClickListener(v -> {
            currentMode = ChartMode.YEARLY;
            setChipSelected(binding.btnDaily, false);
            setChipSelected(binding.btnMonthly, false);
            setChipSelected(binding.btnYearly, true);
            binding.barChartView.setData(yearlyData);
            populateRevenueDetailsList(binding.layoutRevenueDetailsList, binding.tvChartDetailTitle, yearlyData, ChartMode.YEARLY);
        });
    }

    private void populateRevenueDetailsList(LinearLayout container, TextView titleView, List<RevenueByDate> list, ChartMode mode) {
        if (container == null) return;
        container.removeAllViews();

        if (titleView != null) {
            switch (mode) {
                case DAILY:
                    titleView.setText("Chi tiết doanh thu theo ngày:");
                    break;
                case MONTHLY:
                    titleView.setText("Chi tiết doanh thu theo tháng:");
                    break;
                case YEARLY:
                    titleView.setText("Chi tiết doanh thu theo năm:");
                    break;
            }
        }

        if (list == null || list.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText("Chưa có đơn hàng hoàn thành nào trong khoảng thời gian này.");
            emptyTv.setTextSize(12f);
            emptyTv.setTextColor(Color.parseColor("#8A8A8E"));
            emptyTv.setPadding(0, 8, 0, 8);
            container.addView(emptyTv);
            return;
        }

        DecimalFormat fmt = new DecimalFormat("#,###");

        for (int i = 0; i < list.size(); i++) {
            RevenueByDate item = list.get(i);
            View rowView = getLayoutInflater().inflate(R.layout.item_revenue_detail, container, false);

            TextView tvDate = rowView.findViewById(R.id.tvRevenueDate);
            TextView tvOrderCount = rowView.findViewById(R.id.tvRevenueOrderCount);
            TextView tvAmount = rowView.findViewById(R.id.tvRevenueAmount);

            String datePrefix = "";
            if (mode == ChartMode.DAILY) {
                datePrefix = "Ngày ";
            } else if (mode == ChartMode.MONTHLY) {
                datePrefix = "Tháng ";
            } else if (mode == ChartMode.YEARLY) {
                datePrefix = "Năm ";
            }

            if (tvDate != null) {
                tvDate.setText(datePrefix + (item.getDate() != null ? item.getDate() : ""));
            }
            if (tvOrderCount != null) {
                tvOrderCount.setText(item.getOrderCount() + " đơn");
            }
            if (tvAmount != null) {
                tvAmount.setText(fmt.format(item.getRevenue()).replace(',', '.') + "đ");
            }

            container.addView(rowView);
        }
    }

    private void setChipSelected(TextView btn, boolean isSelected) {
        if (isSelected) {
            btn.setBackgroundResource(R.drawable.bg_admin_chip_selected);
            btn.setTextColor(Color.WHITE);
            btn.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            btn.setBackgroundResource(R.drawable.bg_admin_chip_unselected);
            btn.setTextColor(Color.parseColor("#1C1C1E"));
            btn.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private static class ProductSales {
        String productName;
        int salesCount;

        ProductSales(String productName, int salesCount) {
            this.productName = productName;
            this.salesCount = salesCount;
        }
    }
}
