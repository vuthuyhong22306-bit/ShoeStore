package com.example.shoestore.ui.activity;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ActivityCustomerDetailBinding;
import com.example.shoestore.databinding.ItemAdminOrderBinding;
import com.example.shoestore.model.NotificationItem;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.User;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.UserRepository;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CustomerDetailActivity extends AppCompatActivity {
    public static final String EXTRA_USER_ID = "EXTRA_USER_ID";
    public static final String EXTRA_USER_EMAIL = "EXTRA_USER_EMAIL";
    public static final int CANCEL_RETURN_WARNING_THRESHOLD = 3;

    private ActivityCustomerDetailBinding binding;
    private OrderRepository orderRepository;
    private UserRepository userRepository;
    private CustomerOrdersAdapter ordersAdapter;

    private int userId = -1;
    private String userEmail = "";
    private User currentUser;

    private DatabaseReference userRef;
    private ValueEventListener userValueEventListener;

    public static boolean isCancelledOrReturnedStatus(String status) {
        if (status == null || status.trim().isEmpty()) return false;
        String s = status.trim().toLowerCase(Locale.ROOT);
        return s.contains("hủy")
                || s.contains("từ chối")
                || s.contains("hoàn tiền")
                || s.contains("nhận hàng trả")
                || s.contains("yêu cầu trả")
                || s.contains("chấp nhận");
    }

    public static boolean isValidCompletedStatus(String status) {
        if (status == null) return false;
        String s = status.trim();
        return "Đã hoàn thành".equalsIgnoreCase(s) || "Hoàn thành".equalsIgnoreCase(s);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCustomerDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        userId = getIntent().getIntExtra(EXTRA_USER_ID, -1);
        userEmail = getIntent().getStringExtra(EXTRA_USER_EMAIL);

        binding.btnBack.setOnClickListener(v -> finish());

        orderRepository = new OrderRepository(getApplication());
        userRepository = new UserRepository(getApplication());

        ordersAdapter = new CustomerOrdersAdapter();
        binding.rvCustomerOrders.setAdapter(ordersAdapter);

        setupCopyListeners();
        setupNotificationButton();

        loadCustomerInfoRealtime();
        loadCustomerOrders();
    }

    private void setupCopyListeners() {
        binding.btnCopyEmail.setOnClickListener(v -> {
            if (currentUser != null && currentUser.getEmail() != null && !currentUser.getEmail().isEmpty()) {
                copyToClipboard("Email", currentUser.getEmail());
                Toast.makeText(this, "Đã sao chép email", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnCopyPhone.setOnClickListener(v -> {
            if (currentUser != null && currentUser.getPhoneNumber() != null && !currentUser.getPhoneNumber().isEmpty()) {
                copyToClipboard("Phone", currentUser.getPhoneNumber());
                Toast.makeText(this, "Đã sao chép số điện thoại", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            ClipData clip = ClipData.newPlainText(label, text);
            clipboard.setPrimaryClip(clip);
        }
    }

    private DatabaseReference rootUsersRef;

    private void loadCustomerInfoRealtime() {
        if (userId <= 0 && (userEmail == null || userEmail.isEmpty())) return;

        rootUsersRef = FirebaseDatabase.getInstance().getReference("users");

        userValueEventListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                if (!snapshot.exists()) return;

                DataSnapshot userSnap = null;
                if (userId > 0 && snapshot.hasChild(String.valueOf(userId))) {
                    userSnap = snapshot.child(String.valueOf(userId));
                } else {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String emailVal = getSnapString(child, "email");
                        int idVal = getSnapInt(child, "id");
                        if ((userId > 0 && idVal == userId) || (userEmail != null && userEmail.equalsIgnoreCase(emailVal))) {
                            userSnap = child;
                            break;
                        }
                    }
                }

                if (userSnap != null) {
                    userRef = userSnap.getRef();
                    bindUserSnapshot(userSnap);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        rootUsersRef.addValueEventListener(userValueEventListener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (rootUsersRef != null && userValueEventListener != null) {
            rootUsersRef.removeEventListener(userValueEventListener);
        }
    }

    private void bindUserSnapshot(DataSnapshot child) {
        String name = getSnapString(child, "fullName", "name");
        String email = getSnapString(child, "email");
        String phone = getSnapString(child, "phoneNumber", "phone");
        String addr = getSnapString(child, "address");
        String status = getSnapString(child, "status");
        boolean locked = getSnapBoolean(child, "locked", "isLocked") || "locked".equalsIgnoreCase(status);
        long createdAt = getSnapLong(child, "createdAt", "registeredAt");

        String lockReason = getSnapString(child, "lockReason");
        long lockedAt = getSnapLong(child, "lockedAt");
        String lockedBy = getSnapString(child, "lockedBy");

        int parsedId = getSnapInt(child, "id");

        currentUser = new User(
                name != null ? name : "",
                email != null ? email : "",
                "",
                phone != null ? phone : "",
                addr != null ? addr : "",
                "CUSTOMER"
        );
        currentUser.setId(parsedId > 0 ? parsedId : userId);
        currentUser.setStatus(locked ? "locked" : "active");
        currentUser.setLockReason(lockReason);
        currentUser.setLockedAt(lockedAt);
        currentUser.setLockedBy(lockedBy);
        currentUser.setCreatedAt(createdAt);

        // UI Bindings
        String displayName = name != null && !name.trim().isEmpty() ? name : "Chưa cập nhật";
        binding.tvCustomerName.setText(displayName);

        String initial = displayName.substring(0, 1).toUpperCase(Locale.ROOT);
        binding.tvAvatarLetter.setText(initial);

        binding.tvCustomerEmail.setText("Email: " + (email != null && !email.trim().isEmpty() ? email : "Chưa cập nhật"));
        binding.tvCustomerPhone.setText("SĐT: " + (phone != null && !phone.trim().isEmpty() ? phone : "Chưa cập nhật"));
        binding.tvCustomerAddress.setText("Địa chỉ: " + (addr != null && !addr.trim().isEmpty() ? addr : "Chưa cập nhật"));

        if (createdAt > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            binding.tvRegisterDate.setText("Ngày đăng ký: " + sdf.format(new Date(createdAt)));
        } else {
            binding.tvRegisterDate.setText("Ngày đăng ký: Chưa cập nhật");
        }

        if (currentUser.isLocked()) {
            binding.tvCustomerStatusBadge.setText("Bị khóa");
            binding.tvCustomerStatusBadge.setBackgroundResource(R.drawable.bg_badge_pink);
            binding.tvCustomerStatusBadge.setTextColor(Color.parseColor("#D0343C"));

            binding.btnToggleLockDetail.setText("Mở khóa tài khoản");
            binding.btnToggleLockDetail.setBackgroundResource(R.drawable.bg_btn_admin_black);

            binding.layoutLockDetails.setVisibility(View.VISIBLE);
            binding.tvLockReason.setText("Lý do khóa: " + (lockReason != null && !lockReason.trim().isEmpty() ? lockReason : "Chưa cập nhật"));

            String lockDateStr = lockedAt > 0 ? new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(lockedAt)) : "";
            binding.tvLockDateInfo.setText("Thời điểm khóa: " + (lockDateStr.isEmpty() ? "Chưa rõ" : lockDateStr) + (lockedBy != null && !lockedBy.isEmpty() ? " (Bởi Admin ID: " + lockedBy + ")" : ""));
        } else {
            binding.tvCustomerStatusBadge.setText("Hoạt động");
            binding.tvCustomerStatusBadge.setBackgroundResource(R.drawable.bg_badge_green);
            binding.tvCustomerStatusBadge.setTextColor(Color.parseColor("#1E7B3C"));

            binding.btnToggleLockDetail.setText("Khóa tài khoản");
            binding.btnToggleLockDetail.setBackgroundResource(R.drawable.bg_btn_admin_red);

            binding.layoutLockDetails.setVisibility(View.GONE);
        }

        binding.btnToggleLockDetail.setOnClickListener(v -> handleLockToggle());
    }

    private void handleLockToggle() {
        if (currentUser == null) return;

        int adminId = SharedPrefManager.getInstance(this).getUserId();
        if (currentUser.getId() > 0 && currentUser.getId() == adminId) {
            Toast.makeText(this, "Không thể tự khóa tài khoản của chính mình!", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean willLock = !currentUser.isLocked();

        if (willLock) {
            View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_return, null);
            EditText etReason = dialogView.findViewById(R.id.etReason);
            if (etReason != null) etReason.setHint("Nhập lý do khóa tài khoản (bắt buộc)...");

            new AlertDialog.Builder(this)
                    .setTitle("Khóa tài khoản " + currentUser.getFullName())
                    .setMessage("Nhập lý do khóa tài khoản khách hàng:")
                    .setView(dialogView)
                    .setPositiveButton("Khóa tài khoản", (dialog, which) -> {
                        String reason = etReason != null ? etReason.getText().toString().trim() : "";
                        if (reason.isEmpty()) {
                            Toast.makeText(this, "Vui lòng nhập lý do khóa tài khoản!", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        applyLockStateOnFirebase(true, reason);
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Mở khóa tài khoản")
                    .setMessage("Bạn có chắc chắn muốn mở khóa tài khoản " + currentUser.getFullName() + "?")
                    .setPositiveButton("Mở khóa", (dialog, which) -> applyLockStateOnFirebase(false, null))
                    .setNegativeButton("Hủy", null)
                    .show();
        }
    }

    private void applyLockStateOnFirebase(boolean isLock, String reason) {
        if (userRef == null) {
            userRef = FirebaseDatabase.getInstance().getReference("users").child(String.valueOf(currentUser.getId()));
        }

        int adminId = SharedPrefManager.getInstance(this).getUserId();

        Map<String, Object> updates = new HashMap<>();
        if (isLock) {
            updates.put("status", "locked");
            updates.put("locked", true);
            updates.put("isLocked", true);
            updates.put("lockReason", reason);
            updates.put("lockedAt", System.currentTimeMillis());
            updates.put("lockedBy", String.valueOf(adminId));
        } else {
            updates.put("status", "active");
            updates.put("locked", false);
            updates.put("isLocked", false);
            updates.put("lockReason", null);
        }

        userRef.updateChildren(updates).addOnSuccessListener(aVoid -> {
            currentUser.setLocked(isLock);
            currentUser.setStatus(isLock ? "locked" : "active");
            currentUser.setLockReason(reason);
            userRepository.update(currentUser);
            Toast.makeText(CustomerDetailActivity.this, isLock ? "Đã khóa tài khoản khách hàng thành công!" : "Đã mở khóa tài khoản thành công!", Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> {
            Toast.makeText(CustomerDetailActivity.this, "Lỗi cập nhật trên Firebase: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void setupNotificationButton() {
        binding.btnSendNotification.setOnClickListener(v -> {
            if (currentUser == null || currentUser.getId() <= 0) {
                Toast.makeText(this, "Thông tin khách hàng chưa sẵn sàng!", Toast.LENGTH_SHORT).show();
                return;
            }

            LinearLayout layout = new LinearLayout(this);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(50, 30, 50, 30);

            EditText etTitle = new EditText(this);
            etTitle.setHint("Tiêu đề thông báo");

            EditText etContent = new EditText(this);
            etContent.setHint("Nội dung thông báo");

            layout.addView(etTitle);
            layout.addView(etContent);

            new AlertDialog.Builder(this)
                    .setTitle("Gửi thông báo cho " + currentUser.getFullName())
                    .setView(layout)
                    .setPositiveButton("Gửi", (dialog, which) -> {
                        String title = etTitle.getText().toString().trim();
                        String content = etContent.getText().toString().trim();

                        if (title.isEmpty() || content.isEmpty()) {
                            Toast.makeText(this, "Vui lòng nhập đầy đủ tiêu đề và nội dung!", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        sendNotificationToCustomer(title, content);
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });
    }

    private void sendNotificationToCustomer(String title, String content) {
        String notifId = "notif_" + System.currentTimeMillis();
        NotificationItem item = new NotificationItem(
                notifId,
                title,
                content,
                0,
                "CUSTOMER",
                String.valueOf(currentUser.getId()),
                System.currentTimeMillis(),
                false,
                "GENERAL"
        );

        FirebaseDatabase.getInstance().getReference("notifications")
                .child(notifId)
                .setValue(item)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đã gửi thông báo thành công cho " + currentUser.getFullName(), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi gửi thông báo: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void loadCustomerOrders() {
        if (userId <= 0) return;

        orderRepository.getOrdersByUser(userId).observe(this, orders -> {
            List<Order> customerOrders = orders != null ? orders : new ArrayList<>();
            ordersAdapter.setOrders(customerOrders);

            if (customerOrders.isEmpty()) {
                binding.rvCustomerOrders.setVisibility(View.GONE);
                binding.tvEmptyOrders.setVisibility(View.VISIBLE);
            } else {
                binding.rvCustomerOrders.setVisibility(View.VISIBLE);
                binding.tvEmptyOrders.setVisibility(View.GONE);
            }

            // Calculate Order Statistics
            calculateAndDisplayOrderStats(customerOrders);
        });
    }

    private void calculateAndDisplayOrderStats(List<Order> orders) {
        int totalOrders = orders.size();
        double totalSpent = 0;
        int cancelReturnCount = 0;

        for (Order o : orders) {
            String st = o.getStatus();
            if (isValidCompletedStatus(st)) {
                totalSpent += o.getTotalAmount();
            }
            if (isCancelledOrReturnedStatus(st)) {
                cancelReturnCount++;
            }
        }

        binding.tvStatTotalOrders.setText(String.valueOf(totalOrders));

        DecimalFormat df = new DecimalFormat("#,###");
        binding.tvStatTotalSpent.setText(df.format(totalSpent).replace(',', '.') + " ₫");
        binding.tvStatCancelReturn.setText(String.valueOf(cancelReturnCount));

        if (cancelReturnCount >= CANCEL_RETURN_WARNING_THRESHOLD) {
            binding.layoutWarningBanner.setVisibility(View.VISIBLE);
            binding.tvWarningText.setText("Cảnh báo: Khách hàng có " + cancelReturnCount + " đơn hoàn/hủy (ngưỡng >= " + CANCEL_RETURN_WARNING_THRESHOLD + ")! Cần chú ý khi xử lý đơn.");
        } else {
            binding.layoutWarningBanner.setVisibility(View.GONE);
        }
    }

    private static String getSnapString(DataSnapshot snap, String... keys) {
        for (String key : keys) {
            if (snap.hasChild(key)) {
                Object val = snap.child(key).getValue();
                if (val != null) return String.valueOf(val);
            }
        }
        return null;
    }

    private static int getSnapInt(DataSnapshot snap, String key) {
        if (snap.hasChild(key)) {
            Object val = snap.child(key).getValue();
            if (val instanceof Number) return ((Number) val).intValue();
            if (val != null) {
                try {
                    return Integer.parseInt(String.valueOf(val));
                } catch (Exception ignored) {}
            }
        }
        return 0;
    }

    private static long getSnapLong(DataSnapshot snap, String... keys) {
        for (String key : keys) {
            if (snap.hasChild(key)) {
                Object val = snap.child(key).getValue();
                if (val instanceof Number) return ((Number) val).longValue();
                if (val != null) {
                    try {
                        return Long.parseLong(String.valueOf(val));
                    } catch (Exception ignored) {}
                }
            }
        }
        return 0L;
    }

    private static boolean getSnapBoolean(DataSnapshot snap, String... keys) {
        for (String key : keys) {
            if (snap.hasChild(key)) {
                Object val = snap.child(key).getValue();
                if (val instanceof Boolean) return (Boolean) val;
                if (val instanceof Number) return ((Number) val).intValue() != 0;
                if (val != null) return "true".equalsIgnoreCase(String.valueOf(val));
            }
        }
        return false;
    }

    class CustomerOrdersAdapter extends RecyclerView.Adapter<CustomerOrdersAdapter.CustomerOrderViewHolder> {
        private List<Order> ordersList = new ArrayList<>();

        public void setOrders(List<Order> list) {
            this.ordersList = list != null ? list : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public CustomerOrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemAdminOrderBinding binding = ItemAdminOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            return new CustomerOrderViewHolder(binding);
        }

        @Override
        public void onBindViewHolder(@NonNull CustomerOrderViewHolder holder, int position) {
            holder.bind(ordersList.get(position));
        }

        @Override
        public int getItemCount() {
            return ordersList.size();
        }

        class CustomerOrderViewHolder extends RecyclerView.ViewHolder {
            private final ItemAdminOrderBinding binding;

            public CustomerOrderViewHolder(@NonNull ItemAdminOrderBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            public void bind(Order order) {
                binding.tvOrderCode.setText("Đơn #DH" + String.format(Locale.US, "%04d", order.getId()));

                String status = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";
                binding.tvOrderStatusBadge.setText(status);

                if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                    binding.tvOrderStatusBadge.setBackgroundResource(R.drawable.bg_badge_green);
                    binding.tvOrderStatusBadge.setTextColor(Color.parseColor("#1E7B3C"));
                } else if (isCancelledOrReturnedStatus(status)) {
                    binding.tvOrderStatusBadge.setBackgroundResource(R.drawable.bg_badge_pink);
                    binding.tvOrderStatusBadge.setTextColor(Color.parseColor("#D0343C"));
                } else {
                    binding.tvOrderStatusBadge.setBackgroundResource(R.drawable.bg_badge_grey);
                    binding.tvOrderStatusBadge.setTextColor(Color.parseColor("#444444"));
                }

                binding.btnOrderUpdate.setVisibility(View.GONE);

                String dateStr = "";
                if (order.getOrderDate() > 0) {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                    dateStr = sdf.format(new Date(order.getOrderDate()));
                }
                binding.tvOrderSubtitle.setText("Ngày đặt: " + (dateStr.isEmpty() ? "Chưa rõ" : dateStr));

                DecimalFormat df = new DecimalFormat("#,###");
                binding.tvOrderTotalPrice.setText(df.format(order.getTotalAmount()).replace(',', '.') + " ₫");

                binding.btnOrderDetail.setOnClickListener(v -> {
                    Intent intent = new Intent(CustomerDetailActivity.this, OrderDetailActivity.class);
                    intent.putExtra("ORDER_ID", order.getId());
                    startActivity(intent);
                });
            }
        }
    }
}