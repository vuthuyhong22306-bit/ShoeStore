package com.example.shoestore.ui.activity;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.shoestore.databinding.ActivityOrderDetailBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.Review;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.ProductRepository;
import com.example.shoestore.repository.ReviewRepository;
import com.example.shoestore.ui.adapter.OrderDetailAdapter;
import com.example.shoestore.utils.SharedPrefManager;
import androidx.appcompat.app.AlertDialog;
import android.view.LayoutInflater;
import android.widget.RatingBar;
import android.widget.EditText;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class OrderDetailActivity extends AppCompatActivity {
    private ActivityOrderDetailBinding binding;
    private OrderRepository orderRepository;
    private ProductRepository productRepository;
    private ReviewRepository reviewRepository;
    private OrderDetailAdapter adapter;
    private Order currentOrder;
    private int currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Chi tiết đơn hàng");
        }

        if (binding.btnBack != null) {
            binding.btnBack.setOnClickListener(v -> finish());
        }

        int orderId = getIntent().getIntExtra("ORDER_ID", -1);
        orderRepository = new OrderRepository(getApplication());
        productRepository = new ProductRepository(getApplication());
        reviewRepository = new ReviewRepository(getApplication());
        currentUserId = SharedPrefManager.getInstance(this).getUserId();
        
        adapter = new OrderDetailAdapter(productRepository, this);
        binding.rvOrderDetails.setAdapter(adapter);

        orderRepository.getOrderById(orderId).observe(this, order -> {
            if (order != null) {
                currentOrder = order;
                displayOrderInfo(order);
                checkPermissions();
                
                adapter.setOrderInfo(order.getId(), order.getStatus(), currentUserId, reviewRepository, (detail, productName) -> {
                    showReviewDialog(detail, productName, order.getId());
                });
            }
        });

        orderRepository.getOrderDetails(orderId).observe(this, details -> {
            if (details != null) {
                adapter.setDetails(details);
            }
        });

        binding.btnUpdateStatus.setOnClickListener(v -> showUpdateStatusDialog());
    }

    private void displayOrderInfo(Order order) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        String info = "Mã đơn: #DH" + String.format(Locale.getDefault(), "%04d", order.getId()) + "\n" +
                     "Ngày đặt: " + sdf.format(new Date(order.getOrderDate())) + "\n" +
                     "Trạng thái: " + order.getStatus();
        binding.tvOrderInfo.setText(info);

        String delivery = "Người nhận: " + order.getReceiverName() + "\n" +
                          "SĐT: " + order.getPhoneNumber() + "\n" +
                          "Địa chỉ: " + order.getDeliveryAddress() + "\n" +
                          "Thanh toán: " + order.getPaymentMethod();
        binding.tvDeliveryInfo.setText(delivery);

        DecimalFormat df = new DecimalFormat("#,###");
        binding.tvTotalAmount.setText(df.format(order.getTotalAmount()).replace(',', '.') + "đ");
    }

    private void checkPermissions() {
        String role = SharedPrefManager.getInstance(this).getUserRole();
        if (("ADMIN".equals(role) || "STAFF".equals(role)) && !"Đã hoàn thành".equals(currentOrder.getStatus())) {
            binding.btnUpdateStatus.setVisibility(View.VISIBLE);
        } else {
            binding.btnUpdateStatus.setVisibility(View.GONE);
        }
    }

    private void showUpdateStatusDialog() {
        if (currentOrder == null) return;
        String status = currentOrder.getStatus() != null ? currentOrder.getStatus() : "Chờ xác nhận";

        String nextStatus = "";
        if ("Đang xử lý".equalsIgnoreCase(status) || "Chờ xác nhận".equalsIgnoreCase(status)) {
            nextStatus = "Đang giao";
        } else if ("Đang giao".equalsIgnoreCase(status)) {
            nextStatus = "Đã hoàn thành";
        }

        final String finalNextStatus = nextStatus;
        java.util.List<String> options = new java.util.ArrayList<>();
        if (!finalNextStatus.isEmpty()) {
            if ("Đang xử lý".equalsIgnoreCase(status)) {
                options.add("Xác nhận đã nhận tiền (Chuyển sang Đang giao)");
            } else {
                options.add("Chuyển sang " + finalNextStatus);
            }
        }
        options.add("Xem danh mục đơn " + status);

        String[] optionsArray = options.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Cập nhật đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", currentOrder.getId()))
                .setItems(optionsArray, (dialog, which) -> {
                    String selectedOption = optionsArray[which];
                    if (selectedOption.startsWith("Chuyển sang")) {
                        currentOrder.setStatus(finalNextStatus);
                        orderRepository.updateOrderStatus(currentOrder);
                        Toast.makeText(this, "Đã cập nhật đơn hàng sang " + finalNextStatus, Toast.LENGTH_SHORT).show();
                    } else if (selectedOption.startsWith("Xem danh mục")) {
                        android.content.Intent intent = new android.content.Intent(this, ManageOrdersActivity.class);
                        intent.putExtra("TARGET_STATUS", status);
                        intent.putExtra("ORDER_ID", currentOrder.getId());
                        startActivity(intent);
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    private void showReviewDialog(com.example.shoestore.model.OrderDetail detail, String productName, int orderId) {
        android.view.View dialogView = android.view.LayoutInflater.from(this).inflate(com.example.shoestore.R.layout.dialog_review, null);
        android.widget.RatingBar ratingBar = dialogView.findViewById(com.example.shoestore.R.id.ratingBar);
        android.widget.EditText etComment = dialogView.findViewById(com.example.shoestore.R.id.etComment);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Đánh giá sản phẩm")
                .setView(dialogView)
                .setPositiveButton("Gửi", (dialog, which) -> {
                    float rating = ratingBar.getRating();
                    String comment = etComment.getText().toString().trim();
                    String variantInfo = "Size " + detail.getSize() + " · " + detail.getColor();

                    Review review = new Review(
                            detail.getProductId(),
                            productName,
                            currentUserId,
                            SharedPrefManager.getInstance(this).getUserName(),
                            rating,
                            comment,
                            variantInfo,
                            System.currentTimeMillis(),
                            false,
                            orderId
                    );
                    
                    reviewRepository.insertReview(review);
                    android.widget.Toast.makeText(this, "Cảm ơn bạn đã đánh giá!", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
