package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.shoestore.databinding.ActivityOrderTrackingBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.TrackingItem;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.ui.adapter.TrackingAdapter;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderTrackingActivity extends AppCompatActivity {
    private static final String TAG = "OrderTrackingActivity";
    private ActivityOrderTrackingBinding binding;
    private OrderRepository orderRepository;
    private TrackingAdapter trackingAdapter;
    private DatabaseReference orderRef;
    private ValueEventListener firebaseListener;
    private int orderId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderTrackingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        orderId = getIntent().getIntExtra("ORDER_ID", -1);
        if (orderId <= 0) {
            finish();
            return;
        }

        orderRepository = new OrderRepository(getApplication());
        trackingAdapter = new TrackingAdapter();

        binding.rvTrackingHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTrackingHistory.setAdapter(trackingAdapter);

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSupport.setOnClickListener(v -> {
            Intent intent = new Intent(OrderTrackingActivity.this, ChatActivity.class);
            startActivity(intent);
        });

        // First load from Room DB for instant render
        orderRepository.getOrderById(orderId).observe(this, order -> {
            if (order != null) {
                bindOrderHeaderAndInfo(order, null);
            }
        });

        // Attach Realtime Listener to Firebase Realtime Database
        setupFirebaseRealtimeListener();
    }

    private void setupFirebaseRealtimeListener() {
        orderRef = FirebaseDatabase.getInstance().getReference("orders").child(String.valueOf(orderId));
        firebaseListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                Order order = null;
                try {
                    order = snapshot.getValue(Order.class);
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing order snapshot: " + e.getMessage());
                }

                List<TrackingItem> trackingList = new ArrayList<>();
                DataSnapshot trackingSnap = snapshot.child("trackingHistory");
                if (trackingSnap.exists()) {
                    for (DataSnapshot child : trackingSnap.getChildren()) {
                        try {
                            TrackingItem item = child.getValue(TrackingItem.class);
                            if (item != null) {
                                if (item.getId() == null || item.getId().isEmpty()) {
                                    item.setId(child.getKey());
                                }
                                trackingList.add(item);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing tracking item: " + e.getMessage());
                        }
                    }
                }

                if (order != null) {
                    bindOrderHeaderAndInfo(order, trackingList);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Firebase tracking listener cancelled: " + error.getMessage());
            }
        };

        orderRef.addValueEventListener(firebaseListener);
    }

    private void bindOrderHeaderAndInfo(Order order, List<TrackingItem> trackingList) {
        String code = "#DH" + String.format(Locale.getDefault(), "%04d", order.getId());
        binding.tvOrderCode.setText(code);

        String status = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";
        binding.tvStatusBadge.setText(status);

        long orderTime = order.getOrderDate() > 0 ? order.getOrderDate() : System.currentTimeMillis();
        long estDateMin = orderTime + (2L * 24 * 60 * 60 * 1000);
        long estDateMax = orderTime + (3L * 24 * 60 * 60 * 1000);

        SimpleDateFormat sdfMin = new SimpleDateFormat("dd/MM", Locale.getDefault());
        SimpleDateFormat sdfMax = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        String estText = "Dự kiến giao: " + sdfMin.format(new Date(estDateMin)) + " - " + sdfMax.format(new Date(estDateMax));
        binding.tvExpectedDelivery.setText(estText);

        String receiverName = order.getReceiverName() != null ? order.getReceiverName() : "";
        String phone = order.getPhoneNumber() != null ? order.getPhoneNumber() : "";
        binding.tvReceiverInfo.setText("Người nhận: " + receiverName + (phone.isEmpty() ? "" : " · " + phone));

        String address = order.getDeliveryAddress() != null ? order.getDeliveryAddress() : "";
        binding.tvDeliveryAddress.setText("Địa chỉ: " + address);

        // Fallback temporary timeline if Firebase tracking list is empty
        if (trackingList == null || trackingList.isEmpty()) {
            trackingList = buildFallbackTrackingHistory(order);
        }

        trackingAdapter.setMilestones(trackingList);
    }

    private List<TrackingItem> buildFallbackTrackingHistory(Order order) {
        List<TrackingItem> list = new ArrayList<>();
        long baseTime = order.getOrderDate() > 0 ? order.getOrderDate() : System.currentTimeMillis();
        String st = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";

        // Milestone 1: Place Order
        list.add(new TrackingItem(
                "tb_1",
                "cho_xac_nhan",
                "Đặt hàng thành công",
                baseTime,
                "Đơn hàng đang chờ cửa hàng xác nhận"
        ));

        if ("Đang giao".equalsIgnoreCase(st)) {
            list.add(new TrackingItem(
                    "tb_2",
                    "dang_giao",
                    "Đơn hàng đang được giao đến bạn",
                    baseTime + 3600000L,
                    "Shipper đang trên đường giao hàng"
            ));
        } else if ("Đã hoàn thành".equalsIgnoreCase(st) || "Hoàn thành".equalsIgnoreCase(st)) {
            list.add(new TrackingItem(
                    "tb_2",
                    "dang_giao",
                    "Đã bàn giao cho đơn vị vận chuyển",
                    baseTime + 3600000L,
                    "Nhân viên xác nhận và đóng gói đơn hàng"
            ));
            list.add(new TrackingItem(
                    "tb_3",
                    "hoan_thanh",
                    "Giao hàng thành công",
                    baseTime + 86400000L,
                    "Đơn hàng đã được giao thành công"
            ));
        } else if ("Đã hủy".equalsIgnoreCase(st)) {
            long cancelTime = order.getCancelTime() > 0 ? order.getCancelTime() : baseTime + 1800000L;
            String reason = order.getCancelReason() != null ? order.getCancelReason() : (order.getNote() != null ? order.getNote() : "Khách hàng đã hủy đơn");
            list.add(new TrackingItem(
                    "tb_2",
                    "da_huy",
                    "Đơn hàng đã bị hủy",
                    cancelTime,
                    "Lý do: " + reason
            ));
        }
        return list;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (orderRef != null && firebaseListener != null) {
            orderRef.removeEventListener(firebaseListener);
        }
    }
}
