package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Order;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.ui.adapter.OrderAdapter;
import com.example.shoestore.utils.SharedPrefManager;

import java.util.List;

public class CustomerReturnsActivity extends AppCompatActivity implements OrderAdapter.OnOrderActionListener {

    private ImageView btnBack;
    private RecyclerView rvReturnedOrders;
    private View layoutEmpty;

    private OrderRepository orderRepository;
    private OrderAdapter adapter;
    private int userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
            Toast.makeText(this, "Vui lòng đăng nhập để xem lịch sử trả hàng", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_customer_returns);

        btnBack = findViewById(R.id.btnBack);
        rvReturnedOrders = findViewById(R.id.rvReturnedOrders);
        layoutEmpty = findViewById(R.id.layoutEmpty);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        userId = SharedPrefManager.getInstance(this).getUserId();
        orderRepository = new OrderRepository(getApplication());
        adapter = new OrderAdapter(this);

        if (rvReturnedOrders != null) {
            rvReturnedOrders.setAdapter(adapter);
        }

        orderRepository.getOrdersWithCountByUserAndStatus(userId, "Trả hàng").observe(this, orders -> {
            if (orders != null && !orders.isEmpty()) {
                adapter.setOrders(orders);
                if (rvReturnedOrders != null) rvReturnedOrders.setVisibility(View.VISIBLE);
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.GONE);
            } else {
                adapter.setOrders(null);
                if (rvReturnedOrders != null) rvReturnedOrders.setVisibility(View.GONE);
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onOrderDetailClick(Order order) {
        if (order == null) return;
        Intent intent = new Intent(this, OrderDetailActivity.class);
        intent.putExtra("ORDER_ID", order.getId());
        startActivity(intent);
    }

    @Override
    public void onCancelOrderClick(Order order) {
        if (order == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Hủy yêu cầu trả hàng")
                .setMessage("Bạn có chắc chắn muốn hủy yêu cầu này?")
                .setPositiveButton("Đồng ý", (dialog, which) -> {
                    order.setStatus("Đã hoàn thành");
                    orderRepository.updateOrderStatus(order);
                    Toast.makeText(this, "Đã hủy yêu cầu trả hàng", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Quay lại", null)
                .show();
    }

    @Override
    public void onReviewOrderClick(Order order) {
        if (order == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_review, null);
        RatingBar ratingBar = dialogView.findViewById(R.id.ratingBar);

        new AlertDialog.Builder(this)
                .setTitle("Đánh giá đơn hàng #DH" + String.format("%04d", order.getId()))
                .setView(dialogView)
                .setPositiveButton("Gửi đánh giá", (dialog, which) -> {
                    float rating = ratingBar != null ? ratingBar.getRating() : 5;
                    Toast.makeText(this, "Cảm ơn bạn đã đánh giá " + (int) rating + " sao!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onReturnOrderClick(Order order) {
        if (order == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_return, null);
        EditText etReason = dialogView.findViewById(R.id.etReason);

        new AlertDialog.Builder(this)
                .setTitle("Yêu cầu trả hàng / hoàn tiền")
                .setMessage("Vui lòng nhập lý do muốn trả sản phẩm:")
                .setView(dialogView)
                .setPositiveButton("Gửi yêu cầu", (dialog, which) -> {
                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                    String noteText = "Trả hàng: " + (reason.isEmpty() ? "Đã hoàn tiền" : reason);
                    orderRepository.requestReturnOrder(order, noteText, () -> {
                        runOnUiThread(() -> Toast.makeText(this, "Đã gửi yêu cầu trả hàng thành công", Toast.LENGTH_SHORT).show());
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onTrackOrderClick(Order order) {
        if (order == null) return;
        Intent intent = new Intent(this, OrderTrackingActivity.class);
        intent.putExtra("ORDER_ID", order.getId());
        startActivity(intent);
    }

    @Override
    public void onReorderClick(Order order, List<com.example.shoestore.model.OrderDetail> details) {
        onOrderDetailClick(order);
    }
}
