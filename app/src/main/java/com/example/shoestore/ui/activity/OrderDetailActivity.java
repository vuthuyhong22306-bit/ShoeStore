package com.example.shoestore.ui.activity;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ActivityOrderDetailBinding;
import com.example.shoestore.model.CartItem;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.model.Review;
import com.example.shoestore.model.TrackingItem;
import com.example.shoestore.repository.CartRepository;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.ProductRepository;
import com.example.shoestore.repository.ReviewRepository;
import com.example.shoestore.ui.adapter.OrderDetailAdapter;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderDetailActivity extends AppCompatActivity {
    private static final String TAG = "OrderDetailActivity";
    private ActivityOrderDetailBinding binding;
    private OrderRepository orderRepository;
    private ProductRepository productRepository;
    private ReviewRepository reviewRepository;
    private CartRepository cartRepository;
    private OrderDetailAdapter adapter;
    private Order currentOrder;
    private List<OrderDetail> currentDetails = new ArrayList<>();
    private int currentUserId;

    private DatabaseReference orderRef;
    private ValueEventListener firebaseListener;
    private int orderId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderDetailBinding.inflate(getLayoutInflater());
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
        productRepository = new ProductRepository(getApplication());
        reviewRepository = new ReviewRepository(getApplication());
        cartRepository = new CartRepository(getApplication());
        currentUserId = SharedPrefManager.getInstance(this).getUserId();

        adapter = new OrderDetailAdapter(productRepository, this);
        binding.rvOrderDetails.setLayoutManager(new LinearLayoutManager(this));
        binding.rvOrderDetails.setAdapter(adapter);

        binding.btnBack.setOnClickListener(v -> finish());

        // Observe local Room database for initial render
        orderRepository.getOrderById(orderId).observe(this, order -> {
            if (order != null) {
                currentOrder = order;
                displayOrderInfo(order, null);
                checkPermissionsAndSetupButtons();

                String role = SharedPrefManager.getInstance(this).getUserRole();
                adapter.setOrderInfo(order.getId(), order.getStatus(), currentUserId, role, reviewRepository, (detail, productName) -> {
                    showReviewDialog(detail, productName, order.getId());
                });
            }
        });

        orderRepository.getOrderDetails(orderId).observe(this, details -> {
            if (details != null) {
                currentDetails = details;
                adapter.setDetails(details);
                updateSubtotalCalculation(details);
            }
        });

        // Copy Order Code to Clipboard
        binding.btnCopyOrderCode.setOnClickListener(v -> copyOrderCodeToClipboard());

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
                                trackingList.add(item);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing tracking item: " + e.getMessage());
                        }
                    }
                }

                if (order != null) {
                    currentOrder = order;
                    displayOrderInfo(order, trackingList);
                    checkPermissionsAndSetupButtons();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Firebase order listener cancelled: " + error.getMessage());
            }
        };

        orderRef.addValueEventListener(firebaseListener);
    }

    private void displayOrderInfo(Order order, List<TrackingItem> trackingList) {
        String orderCodeStr = "#DH" + String.format(Locale.getDefault(), "%04d", order.getId());
        binding.tvOrderCode.setText("Mã đơn: " + orderCodeStr);

        // Customer receiver & delivery info
        String receiverName = order.getReceiverName() != null ? order.getReceiverName() : "";
        String phone = order.getPhoneNumber() != null ? order.getPhoneNumber() : "";
        binding.tvReceiverInfo.setText("Người nhận: " + receiverName + (phone.isEmpty() ? "" : " · " + phone));

        String address = order.getDeliveryAddress() != null ? order.getDeliveryAddress() : "";
        binding.tvDeliveryAddress.setText("Địa chỉ: " + address);

        // Status Header / Timeline logic
        String status = order.getStatus() != null ? order.getStatus().trim() : "Chờ xác nhận";

        // Payment info display logic
        String paymentMethod = order.getPaymentMethod() != null ? order.getPaymentMethod() : "COD";
        String payStatus = order.getPaymentStatus();
        String payStatusStr;

        if ("Đã hủy".equalsIgnoreCase(status) || "Từ chối".equalsIgnoreCase(status)) {
            payStatusStr = "Đã hủy";
        } else if ("Chuyển khoản".equalsIgnoreCase(paymentMethod)) {
            if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
                payStatusStr = "Chờ xác nhận";
            } else {
                payStatusStr = "Đã thanh toán";
            }
        } else { // COD
            if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)
                    || "Đã nhận hàng trả".equalsIgnoreCase(status) || "Đã hoàn tiền".equalsIgnoreCase(status)
                    || "da_thanh_toan".equalsIgnoreCase(payStatus) || "Đã thanh toán".equalsIgnoreCase(payStatus)) {
                payStatusStr = "Đã thanh toán";
            } else {
                payStatusStr = "Chưa thanh toán";
            }
        }

        binding.tvPaymentInfo.setText("Thanh toán: " + paymentMethod + " · " + payStatusStr);
        boolean isReturnOrCancelled = "Đã hoàn tiền".equalsIgnoreCase(status)
                || "Đã hoàn trả".equalsIgnoreCase(status)
                || "Yêu cầu trả hàng".equalsIgnoreCase(status)
                || "Chờ duyệt".equalsIgnoreCase(status)
                || "Đã chấp nhận".equalsIgnoreCase(status)
                || "Đã chấp nhận trả".equalsIgnoreCase(status)
                || "Đã nhận hàng trả".equalsIgnoreCase(status)
                || "Đã nhận hàng".equalsIgnoreCase(status)
                || "Đã từ chối".equalsIgnoreCase(status)
                || "Từ chối trả".equalsIgnoreCase(status)
                || "Đã hủy".equalsIgnoreCase(status)
                || "Từ chối".equalsIgnoreCase(status);

        if (isReturnOrCancelled) {
            binding.layoutActiveTimeline.setVisibility(View.GONE);
            binding.layoutCancelledView.setVisibility(View.VISIBLE);

            String badgeText = status;
            int badgeBg = R.drawable.bg_badge_red_solid;
            int textColor = 0xFFC4111F;
            String reasonStr = "";

            if ("Đã hoàn tiền".equalsIgnoreCase(status) || "Đã hoàn trả".equalsIgnoreCase(status)) {
                badgeText = "Đã hoàn tiền";
                badgeBg = R.drawable.bg_badge_completed_green;
                textColor = 0xFF2E7D32;
                reasonStr = "Đơn hàng đã được hoàn tiền thành công.";
            } else if ("Yêu cầu trả hàng".equalsIgnoreCase(status) || "Chờ duyệt".equalsIgnoreCase(status)) {
                badgeText = "Yêu cầu trả hàng";
                badgeBg = R.drawable.bg_badge_pending_orange;
                textColor = 0xFFE65100;
                String note = order.getNote();
                if (note != null && note.startsWith("Trả hàng: ")) note = note.substring("Trả hàng: ".length());
                reasonStr = "Lý do: " + (note != null && !note.trim().isEmpty() ? note : "Khách hàng gửi yêu cầu trả hàng");
            } else if ("Đã chấp nhận".equalsIgnoreCase(status) || "Đã chấp nhận trả".equalsIgnoreCase(status)) {
                badgeText = "Đã chấp nhận trả";
                badgeBg = R.drawable.bg_badge_pending_orange;
                textColor = 0xFFE65100;
                reasonStr = "Cửa hàng đã chấp nhận yêu cầu trả hàng.";
            } else if ("Đã nhận hàng trả".equalsIgnoreCase(status) || "Đã nhận hàng".equalsIgnoreCase(status)) {
                badgeText = "Đã nhận hàng trả";
                badgeBg = R.drawable.bg_badge_completed_green;
                textColor = 0xFF2E7D32;
                reasonStr = "Đã nhận lại sản phẩm trả, chờ xử lý hoàn tiền.";
            } else if ("Đã từ chối".equalsIgnoreCase(status) || "Từ chối trả".equalsIgnoreCase(status)) {
                badgeText = "Đã từ chối trả";
                badgeBg = R.drawable.bg_badge_cancelled_grey;
                textColor = 0xFF757575;
                String reason = order.getCancelReason() != null ? order.getCancelReason() : order.getNote();
                reasonStr = "Lý do từ chối: " + (reason != null && !reason.trim().isEmpty() ? reason : "Yêu cầu không phù hợp");
            } else { // Đã hủy
                badgeText = "Đã hủy";
                badgeBg = R.drawable.bg_badge_red_solid;
                textColor = 0xFFC4111F;
                String reason = order.getCancelReason() != null ? order.getCancelReason()
                        : (order.getNote() != null ? order.getNote() : "Người dùng đã hủy đơn");
                reasonStr = "Lý do hủy: " + reason;
            }

            if (binding.tvCancelledBadge != null) {
                binding.tvCancelledBadge.setText(badgeText);
                binding.tvCancelledBadge.setBackgroundResource(badgeBg);
            }
            binding.tvCancelledReason.setText(reasonStr);
            binding.tvCancelledReason.setTextColor(textColor);

            long cTime = order.getCancelTime() > 0 ? order.getCancelTime() : order.getOrderDate();
            if (cTime > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                binding.tvCancelledTime.setText(sdf.format(new Date(cTime)));
            } else {
                binding.tvCancelledTime.setText("");
            }
        } else {
            binding.layoutActiveTimeline.setVisibility(View.VISIBLE);
            binding.layoutCancelledView.setVisibility(View.GONE);

            // Extract times from trackingHistory if available
            long step1Time = order.getOrderDate();
            long step2Time = 0;
            long step3Time = 0;

            if (trackingList != null) {
                for (TrackingItem ti : trackingList) {
                    if ("cho_xac_nhan".equalsIgnoreCase(ti.getStatus()) && ti.getTime() > 0) {
                        step1Time = ti.getTime();
                    } else if ("dang_giao".equalsIgnoreCase(ti.getStatus()) && ti.getTime() > 0) {
                        step2Time = ti.getTime();
                    } else if ("hoan_thanh".equalsIgnoreCase(ti.getStatus()) && ti.getTime() > 0) {
                        step3Time = ti.getTime();
                    }
                }
            }

            SimpleDateFormat sdfStep = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
            if (step1Time > 0) {
                binding.tvStep1Time.setText(sdfStep.format(new Date(step1Time)));
                binding.tvStep1Time.setVisibility(View.VISIBLE);
            } else {
                binding.tvStep1Time.setVisibility(View.GONE);
            }

            if (step2Time > 0) {
                binding.tvStep2Time.setText(sdfStep.format(new Date(step2Time)));
                binding.tvStep2Time.setVisibility(View.VISIBLE);
            } else {
                binding.tvStep2Time.setVisibility(View.GONE);
            }

            if (step3Time > 0) {
                binding.tvStep3Time.setText(sdfStep.format(new Date(step3Time)));
                binding.tvStep3Time.setVisibility(View.VISIBLE);
            } else {
                binding.tvStep3Time.setVisibility(View.GONE);
            }

            // Update step graphics based on current status
            if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
                // Step 1: Active current
                binding.ivStep1.setImageResource(R.drawable.ic_tracking_current_red);
                binding.tvStep1Title.setTextColor(Color.parseColor("#C4111F"));
                binding.lineConnector1.setBackgroundColor(Color.parseColor("#E0E0E0"));

                // Step 2 & 3: Future
                binding.ivStep2.setImageResource(R.drawable.ic_tracking_future_grey);
                binding.tvStep2Title.setTextColor(Color.parseColor("#888888"));
                binding.lineConnector2.setBackgroundColor(Color.parseColor("#E0E0E0"));

                binding.ivStep3.setImageResource(R.drawable.ic_tracking_future_grey);
                binding.tvStep3Title.setTextColor(Color.parseColor("#888888"));

            } else if ("Đang giao".equalsIgnoreCase(status)) {
                // Step 1: Completed
                binding.ivStep1.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvStep1Title.setTextColor(Color.parseColor("#C4111F"));
                binding.lineConnector1.setBackgroundColor(Color.parseColor("#C4111F"));

                // Step 2: Active current (Checkmark)
                binding.ivStep2.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvStep2Title.setTextColor(Color.parseColor("#C4111F"));
                binding.lineConnector2.setBackgroundColor(Color.parseColor("#E0E0E0"));

                // Step 3: Future
                binding.ivStep3.setImageResource(R.drawable.ic_tracking_future_grey);
                binding.tvStep3Title.setTextColor(Color.parseColor("#888888"));

            } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                // All steps completed
                binding.ivStep1.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvStep1Title.setTextColor(Color.parseColor("#C4111F"));
                binding.lineConnector1.setBackgroundColor(Color.parseColor("#C4111F"));

                binding.ivStep2.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvStep2Title.setTextColor(Color.parseColor("#C4111F"));
                binding.lineConnector2.setBackgroundColor(Color.parseColor("#C4111F"));

                binding.ivStep3.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvStep3Title.setTextColor(Color.parseColor("#C4111F"));
            }
        }

        // Summary Card totals
        DecimalFormat df = new DecimalFormat("#,###");
        double shippingFee = order.getShippingFee() > 0 ? order.getShippingFee() : (order.getTotalAmount() >= 500000 ? 0 : 15000);
        binding.tvShippingFeeAmount.setText(df.format(shippingFee).replace(',', '.') + " ₫");

        String coupon = order.getCouponCode() != null ? order.getCouponCode() : order.getDiscountCode();
        if (coupon != null && !coupon.trim().isEmpty() && order.getDiscountAmount() > 0) {
            binding.layoutDiscountRow.setVisibility(View.VISIBLE);
            binding.tvDiscountTitle.setText("Mã giảm giá (" + coupon + ")");
            binding.tvDiscountAmount.setText("-" + df.format(order.getDiscountAmount()).replace(',', '.') + " ₫");
        } else {
            binding.layoutDiscountRow.setVisibility(View.GONE);
        }

        binding.tvTotalAmount.setText(df.format(order.getTotalAmount()).replace(',', '.') + " ₫");
    }

    private void updateSubtotalCalculation(List<OrderDetail> details) {
        double subtotal = 0;
        if (details != null) {
            for (OrderDetail d : details) {
                subtotal += d.getPrice() * d.getQuantity();
            }
        }
        DecimalFormat df = new DecimalFormat("#,###");
        binding.tvSubtotalAmount.setText(df.format(subtotal).replace(',', '.') + " ₫");
    }

    private void checkPermissionsAndSetupButtons() {
        if (currentOrder == null) return;
        String role = SharedPrefManager.getInstance(this).getUserRole();
        String status = currentOrder.getStatus() != null ? currentOrder.getStatus() : "Chờ xác nhận";
        boolean isStaffOrAdmin = "ADMIN".equalsIgnoreCase(role) || "STAFF".equalsIgnoreCase(role);

        // Staff / Admin Controls
        if (isStaffOrAdmin && !Order.isFinalStatus(status)) {
            binding.btnUpdateStatusStaff.setVisibility(View.VISIBLE);
            binding.btnUpdateStatusStaff.setOnClickListener(v -> showStaffUpdateStatusDialog());
        } else {
            binding.btnUpdateStatusStaff.setVisibility(View.GONE);
        }

        // Hide all bottom action buttons by default
        binding.btnCancelOrder.setVisibility(View.GONE);
        binding.btnSupport.setVisibility(View.GONE);
        binding.btnTrackOrder.setVisibility(View.GONE);
        binding.btnReorder.setVisibility(View.GONE);
        binding.btnReview.setVisibility(View.GONE);
        binding.btnReturn.setVisibility(View.GONE);

        // ONLY CUSTOMERS SEE CUSTOMER ACTION BUTTONS
        if (!isStaffOrAdmin) {
            if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
                binding.btnCancelOrder.setVisibility(View.VISIBLE);
                binding.btnCancelOrder.setOnClickListener(v -> showCancelOrderDialog());

            } else if ("Đang giao".equalsIgnoreCase(status)) {
                binding.btnSupport.setVisibility(View.VISIBLE);
                binding.btnTrackOrder.setVisibility(View.VISIBLE);

                binding.btnSupport.setOnClickListener(v -> {
                    Intent intent = new Intent(OrderDetailActivity.this, ChatActivity.class);
                    startActivity(intent);
                });

                binding.btnTrackOrder.setOnClickListener(v -> {
                    Intent intent = new Intent(OrderDetailActivity.this, OrderTrackingActivity.class);
                    intent.putExtra("ORDER_ID", currentOrder.getId());
                    startActivity(intent);
                });

            } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                binding.btnReorder.setVisibility(View.VISIBLE);
                binding.btnReorder.setOnClickListener(v -> performReorder());

                if (!currentOrder.isReviewed()) {
                    binding.btnReview.setVisibility(View.VISIBLE);
                    binding.btnReview.setOnClickListener(v -> {
                        if (!currentDetails.isEmpty()) {
                            OrderDetail firstDetail = currentDetails.get(0);
                            showReviewDialog(firstDetail, firstDetail.getProductName() != null ? firstDetail.getProductName() : "Sản phẩm", currentOrder.getId());
                        }
                    });
                }

                binding.btnReturn.setVisibility(View.VISIBLE);
                binding.btnReturn.setOnClickListener(v -> showReturnDialog());

            } else if ("Đã hủy".equalsIgnoreCase(status)) {
                binding.btnReorder.setVisibility(View.VISIBLE);
                binding.btnReorder.setOnClickListener(v -> performReorder());
            }
        }

        boolean hasAnyBottomButton = (binding.btnCancelOrder.getVisibility() == View.VISIBLE)
                || (binding.btnSupport.getVisibility() == View.VISIBLE)
                || (binding.btnTrackOrder.getVisibility() == View.VISIBLE)
                || (binding.btnReorder.getVisibility() == View.VISIBLE)
                || (binding.btnReview.getVisibility() == View.VISIBLE)
                || (binding.btnReturn.getVisibility() == View.VISIBLE);

        binding.layoutBottomBar.setVisibility(hasAnyBottomButton ? View.VISIBLE : View.GONE);
    }

    private void copyOrderCodeToClipboard() {
        if (currentOrder == null) return;
        String code = "#DH" + String.format(Locale.getDefault(), "%04d", currentOrder.getId());
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("OrderCode", code);
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Đã sao chép mã đơn hàng: " + code, Toast.LENGTH_SHORT).show();
        }
    }

    private void showCancelOrderDialog() {
        if (currentOrder == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_return, null);
        EditText etReason = dialogView.findViewById(R.id.etReason);
        if (etReason != null) {
            etReason.setHint("Nhập lý do hủy đơn hàng (tùy chọn)...");
        }

        new AlertDialog.Builder(this)
                .setTitle("Hủy đơn hàng")
                .setMessage("Bạn có chắc chắn muốn hủy đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", currentOrder.getId()) + "?")
                .setView(dialogView)
                .setPositiveButton("Hủy đơn", (dialog, which) -> {
                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                    if (reason.isEmpty()) {
                        reason = "Người dùng đổi ý không mua nữa";
                    }
                    currentOrder.setCancelReason(reason);
                    currentOrder.setCancelTime(System.currentTimeMillis());
                    currentOrder.setStatus("Đã hủy");

                    orderRepository.cancelOrder(currentOrder, () -> runOnUiThread(() -> {
                        Toast.makeText(this, "Đã hủy đơn hàng thành công", Toast.LENGTH_SHORT).show();
                    }));
                })
                .setNegativeButton("Quay lại", null)
                .show();
    }

    private void performReorder() {
        if (currentDetails == null || currentDetails.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy sản phẩm để mua lại!", Toast.LENGTH_SHORT).show();
            return;
        }

        int count = 0;
        for (OrderDetail detail : currentDetails) {
            CartItem item = new CartItem(currentUserId, detail.getProductId(), detail.getSize(), detail.getColor(), detail.getQuantity());
            cartRepository.addToCart(item, 999, null);
            count++;
        }

        Toast.makeText(this, "Đã thêm " + count + " sản phẩm vào giỏ hàng!", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, CustomerMainActivity.class);
        intent.putExtra("OPEN_CART", true);
        startActivity(intent);
    }

    private void showReturnDialog() {
        if (currentOrder == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_return, null);
        EditText etReason = dialogView.findViewById(R.id.etReason);

        new AlertDialog.Builder(this)
                .setTitle("Yêu cầu trả hàng / hoàn tiền")
                .setMessage("Vui lòng nhập lý do muốn trả sản phẩm:")
                .setView(dialogView)
                .setPositiveButton("Gửi yêu cầu", (dialog, which) -> {
                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                    String noteText = "Trả hàng: " + (reason.isEmpty() ? "Sản phẩm không vừa/lỗi" : reason);
                    orderRepository.requestReturnOrder(currentOrder, noteText, () -> runOnUiThread(() -> {
                        Toast.makeText(this, "Đã gửi yêu cầu trả hàng thành công", Toast.LENGTH_SHORT).show();
                    }));
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showStaffUpdateStatusDialog() {
        if (currentOrder == null) return;
        String status = currentOrder.getStatus() != null ? currentOrder.getStatus() : "Chờ xác nhận";

        if (Order.isFinalStatus(status)) {
            Toast.makeText(this, "Đơn hàng đã ở trạng thái cuối, không thể cập nhật thêm!", Toast.LENGTH_SHORT).show();
            return;
        }

        String nextStatus = "";
        String actionPrompt = "";
        if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
            nextStatus = "Đang giao";
            actionPrompt = "Xác nhận và chuyển đơn hàng sang trạng thái Đang giao";
        } else if ("Đang giao".equalsIgnoreCase(status)) {
            nextStatus = "Đã hoàn thành";
            actionPrompt = "Xác nhận đơn hàng đã giao thành công (Đã hoàn thành)";
        } else {
            Toast.makeText(this, "Đơn hàng đã ở trạng thái cuối (" + status + ")", Toast.LENGTH_SHORT).show();
            return;
        }

        final String targetStatus = nextStatus;

        new AlertDialog.Builder(this)
                .setTitle("Cập nhật đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", currentOrder.getId()))
                .setMessage(actionPrompt)
                .setPositiveButton("Xác nhận chuyển", (dialog, which) -> {
                    currentOrder.setStatus(targetStatus);
                    orderRepository.updateOrderStatus(currentOrder);
                    Toast.makeText(this, "Đã cập nhật đơn hàng sang " + targetStatus, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showReviewDialog(OrderDetail detail, String productName, int orderId) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_review, null);
        RatingBar ratingBar = dialogView.findViewById(R.id.ratingBar);
        EditText etComment = dialogView.findViewById(R.id.etComment);

        new AlertDialog.Builder(this)
                .setTitle("Đánh giá sản phẩm")
                .setView(dialogView)
                .setPositiveButton("Gửi", (dialog, which) -> {
                    float rating = ratingBar != null ? ratingBar.getRating() : 5.0f;
                    String comment = etComment != null ? etComment.getText().toString().trim() : "";
                    String variantInfo = "Size " + detail.getSize() + " · " + detail.getColor();

                    Review review = new Review(
                            detail.getProductId(),
                            productName != null ? productName : "Sản phẩm",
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

                    currentOrder.setReviewed(true);
                    currentOrder.setReviewedAt(System.currentTimeMillis());
                    orderRepository.updateOrder(currentOrder);

                    Toast.makeText(this, "Cảm ơn bạn đã đánh giá sản phẩm!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (orderRef != null && firebaseListener != null) {
            orderRef.removeEventListener(firebaseListener);
        }
    }
}
