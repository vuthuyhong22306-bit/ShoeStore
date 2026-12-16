package com.example.shoestore.ui.activity;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ActivityAdminAccountsBinding;
import com.example.shoestore.databinding.ItemAdminAccountBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.User;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.UserRepository;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class AdminAccountsActivity extends AppCompatActivity {
    private static final String TAG = "AdminAccounts";
    private ActivityAdminAccountsBinding binding;
    private UserRepository userRepository;
    private OrderRepository orderRepository;
    private AccountAdapter adapter;
    private List<User> allFirebaseUsers = new ArrayList<>();
    private boolean isStaffTabSelected = true;

    private String searchQuery = "";
    private String selectedStatusFilter = "ALL"; // ALL, ACTIVE, LOCKED
    private String selectedSortOption = "NEWEST"; // NEWEST, ORDERS, SPENT

    // Cached lightweight stats maps by UserId
    private final Map<Integer, Long> lastPurchaseDateMap = new HashMap<>();
    private final Map<Integer, Integer> cancelReturnCountMap = new HashMap<>();
    private final Map<Integer, Integer> totalOrdersCountMap = new HashMap<>();
    private final Map<Integer, Double> totalSpentMap = new HashMap<>();

    private DatabaseReference usersRef;
    private ValueEventListener usersValueEventListener;

    public static String removeAccents(String src) {
        if (src == null) return "";
        String nfdNormalizedString = Normalizer.normalize(src, Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
        return pattern.matcher(nfdNormalizedString).replaceAll("").replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminAccountsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        binding.btnBack.setOnClickListener(v -> finish());

        userRepository = new UserRepository(getApplication());
        orderRepository = new OrderRepository(getApplication());
        adapter = new AccountAdapter();
        binding.rvAdminAccounts.setAdapter(adapter);

        binding.tabStaff.setOnClickListener(v -> selectTab(true));
        binding.tabCustomer.setOnClickListener(v -> selectTab(false));

        binding.btnAddStaff.setOnClickListener(v -> showAddEditStaffDialog(null));

        setupSearchAndFilterControls();
        observeAllOrdersForStats();
        initFirebaseRealtimeUsersListener();
    }

    private void setupSearchAndFilterControls() {
        binding.etSearchAccount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim();
                filterAndDisplayAccounts();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Status Filter Chips
        binding.chipStatusAll.setOnClickListener(v -> setStatusFilter("ALL"));
        binding.chipStatusActive.setOnClickListener(v -> setStatusFilter("ACTIVE"));
        binding.chipStatusLocked.setOnClickListener(v -> setStatusFilter("LOCKED"));

        // Sort Options Chips
        binding.chipSortNewest.setOnClickListener(v -> setSortOption("NEWEST"));
        binding.chipSortOrders.setOnClickListener(v -> setSortOption("ORDERS"));
        binding.chipSortSpent.setOnClickListener(v -> setSortOption("SPENT"));
    }

    private void setStatusFilter(String filter) {
        this.selectedStatusFilter = filter;
        updateStatusChipStyles();
        filterAndDisplayAccounts();
    }

    private void updateStatusChipStyles() {
        int selectedBg = R.drawable.bg_admin_chip_selected;
        int unselectedBg = R.drawable.bg_admin_chip_unselected;

        binding.chipStatusAll.setBackgroundResource("ALL".equals(selectedStatusFilter) ? selectedBg : unselectedBg);
        binding.chipStatusAll.setTextColor("ALL".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#1C1C1E"));

        binding.chipStatusActive.setBackgroundResource("ACTIVE".equals(selectedStatusFilter) ? selectedBg : unselectedBg);
        binding.chipStatusActive.setTextColor("ACTIVE".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#1C1C1E"));

        binding.chipStatusLocked.setBackgroundResource("LOCKED".equals(selectedStatusFilter) ? selectedBg : unselectedBg);
        binding.chipStatusLocked.setTextColor("LOCKED".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#1C1C1E"));
    }

    private void setSortOption(String option) {
        this.selectedSortOption = option;
        updateSortChipStyles();
        filterAndDisplayAccounts();
    }

    private void updateSortChipStyles() {
        int selectedBg = R.drawable.bg_admin_chip_selected;
        int unselectedBg = R.drawable.bg_admin_chip_unselected;

        binding.chipSortNewest.setBackgroundResource("NEWEST".equals(selectedSortOption) ? selectedBg : unselectedBg);
        binding.chipSortNewest.setTextColor("NEWEST".equals(selectedSortOption) ? Color.WHITE : Color.parseColor("#1C1C1E"));

        binding.chipSortOrders.setBackgroundResource("ORDERS".equals(selectedSortOption) ? selectedBg : unselectedBg);
        binding.chipSortOrders.setTextColor("ORDERS".equals(selectedSortOption) ? Color.WHITE : Color.parseColor("#1C1C1E"));

        binding.chipSortSpent.setBackgroundResource("SPENT".equals(selectedSortOption) ? selectedBg : unselectedBg);
        binding.chipSortSpent.setTextColor("SPENT".equals(selectedSortOption) ? Color.WHITE : Color.parseColor("#1C1C1E"));
    }

    private void observeAllOrdersForStats() {
        orderRepository.getAllOrders().observe(this, orders -> {
            lastPurchaseDateMap.clear();
            cancelReturnCountMap.clear();
            totalOrdersCountMap.clear();
            totalSpentMap.clear();

            if (orders != null) {
                for (Order o : orders) {
                    if (o == null || o.getUserId() <= 0) continue;
                    int uid = o.getUserId();

                    // Total orders count
                    totalOrdersCountMap.put(uid, getMapInt(totalOrdersCountMap, uid) + 1);

                    // Last purchase date
                    long oDate = o.getOrderDate();
                    if (oDate > getMapLong(lastPurchaseDateMap, uid)) {
                        lastPurchaseDateMap.put(uid, oDate);
                    }

                    // Cancelled / Returned count
                    String st = o.getStatus();
                    if (CustomerDetailActivity.isCancelledOrReturnedStatus(st)) {
                        cancelReturnCountMap.put(uid, getMapInt(cancelReturnCountMap, uid) + 1);
                    }

                    // Total spent on valid completed orders
                    if (CustomerDetailActivity.isValidCompletedStatus(st)) {
                        totalSpentMap.put(uid, getMapDouble(totalSpentMap, uid) + o.getTotalAmount());
                    }
                }
            }

            if (!isStaffTabSelected) {
                filterAndDisplayAccounts();
            }
        });
    }

    private void initFirebaseRealtimeUsersListener() {
        usersRef = FirebaseDatabase.getInstance().getReference("users");

        usersValueEventListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<User> list = new ArrayList<>();

                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            User user = null;
                            try {
                                user = child.getValue(User.class);
                            } catch (Exception e) {
                                Log.w(TAG, "Error parsing User.class: " + e.getMessage());
                            }

                            if (user == null) {
                                String name = getSnapString(child, "fullName", "name");
                                String email = getSnapString(child, "email");
                                String pwd = getSnapString(child, "password");
                                String phone = getSnapString(child, "phoneNumber", "phone");
                                String addr = getSnapString(child, "address");
                                String role = getSnapString(child, "role");
                                boolean locked = getSnapBoolean(child, "locked", "isLocked");

                                user = new User(
                                        name != null ? name : "",
                                        email != null ? email : "",
                                        pwd != null ? pwd : "",
                                        phone != null ? phone : "",
                                        addr != null ? addr : "Việt Nam",
                                        role != null ? role : "CUSTOMER"
                                );
                                user.setLocked(locked);
                            }

                            String statusVal = getSnapString(child, "status");
                            boolean lockedVal = getSnapBoolean(child, "locked", "isLocked") || "locked".equalsIgnoreCase(statusVal);
                            user.setLocked(lockedVal);
                            user.setStatus(lockedVal ? "locked" : "active");
                            user.setLockReason(getSnapString(child, "lockReason"));
                            user.setLockedAt(getSnapLong(child, "lockedAt"));
                            user.setLockedBy(getSnapString(child, "lockedBy"));
                            user.setCreatedAt(getSnapLong(child, "createdAt", "registeredAt"));

                            int parsedId = getSnapInt(child, "id");
                            if (parsedId > 0) {
                                user.setId(parsedId);
                            } else {
                                try {
                                    user.setId(Integer.parseInt(child.getKey()));
                                } catch (Exception ignored) {}
                            }

                            list.add(user);
                        } catch (Exception ex) {
                            Log.e(TAG, "Error processing user snapshot: " + ex.getMessage());
                        }
                    }
                }

                allFirebaseUsers = list;
                filterAndDisplayAccounts();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(AdminAccountsActivity.this, "Lỗi đọc danh sách tài khoản: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        usersRef.addValueEventListener(usersValueEventListener);
    }

    private void selectTab(boolean isStaff) {
        isStaffTabSelected = isStaff;
        if (isStaffTabSelected) {
            binding.tabStaff.setBackgroundResource(R.drawable.bg_admin_chip_selected);
            binding.tabStaff.setTextColor(Color.WHITE);
            binding.tabStaff.setTypeface(null, android.graphics.Typeface.BOLD);

            binding.tabCustomer.setBackgroundResource(R.drawable.bg_admin_chip_unselected);
            binding.tabCustomer.setTextColor(Color.parseColor("#1C1C1E"));
            binding.tabCustomer.setTypeface(null, android.graphics.Typeface.NORMAL);

            binding.layoutSearch.setVisibility(View.GONE);
            binding.layoutCustomerControls.setVisibility(View.GONE);
            binding.tvCustomerNote.setVisibility(View.GONE);
            binding.btnAddStaff.setVisibility(View.VISIBLE);
        } else {
            binding.tabCustomer.setBackgroundResource(R.drawable.bg_admin_chip_selected);
            binding.tabCustomer.setTextColor(Color.WHITE);
            binding.tabCustomer.setTypeface(null, android.graphics.Typeface.BOLD);

            binding.tabStaff.setBackgroundResource(R.drawable.bg_admin_chip_unselected);
            binding.tabStaff.setTextColor(Color.parseColor("#1C1C1E"));
            binding.tabStaff.setTypeface(null, android.graphics.Typeface.NORMAL);

            binding.layoutSearch.setVisibility(View.VISIBLE);
            binding.layoutCustomerControls.setVisibility(View.VISIBLE);
            binding.tvCustomerNote.setVisibility(View.VISIBLE);
            binding.btnAddStaff.setVisibility(View.GONE);
        }
        filterAndDisplayAccounts();
    }

    private void filterAndDisplayAccounts() {
        List<User> filtered = new ArrayList<>();
        String normalizedQuery = removeAccents(searchQuery);

        for (User u : allFirebaseUsers) {
            String role = u.getRole() != null ? u.getRole().trim().toUpperCase() : "CUSTOMER";
            boolean isStaffRole = "STAFF".equals(role) || "ADMIN".equals(role) || "NHANVIEN".equals(role);
            boolean isCustomerRole = "CUSTOMER".equals(role) || "KHACHHANG".equals(role);

            if (isStaffTabSelected) {
                if (isStaffRole) filtered.add(u);
            } else {
                if (isCustomerRole) {
                    // Status Filter
                    boolean matchesStatus = "ALL".equals(selectedStatusFilter)
                            || ("ACTIVE".equals(selectedStatusFilter) && !u.isLocked())
                            || ("LOCKED".equals(selectedStatusFilter) && u.isLocked());

                    // Search Filter
                    String nameNorm = removeAccents(u.getFullName());
                    String emailNorm = u.getEmail() != null ? u.getEmail().toLowerCase(Locale.ROOT) : "";
                    String phoneNorm = u.getPhoneNumber() != null ? u.getPhoneNumber() : "";

                    boolean matchesSearch = normalizedQuery.isEmpty()
                            || nameNorm.contains(normalizedQuery)
                            || emailNorm.contains(normalizedQuery)
                            || phoneNorm.contains(normalizedQuery);

                    if (matchesStatus && matchesSearch) {
                        filtered.add(u);
                    }
                }
            }
        }

        // Sorting for Customer List
        if (!isStaffTabSelected) {
            if ("NEWEST".equals(selectedSortOption)) {
                Collections.sort(filtered, (u1, u2) -> Long.compare(u2.getCreatedAt(), u1.getCreatedAt()));
            } else if ("ORDERS".equals(selectedSortOption)) {
                Collections.sort(filtered, (u1, u2) -> {
                    int count1 = getMapInt(totalOrdersCountMap, u1.getId());
                    int count2 = getMapInt(totalOrdersCountMap, u2.getId());
                    return Integer.compare(count2, count1);
                });
            } else if ("SPENT".equals(selectedSortOption)) {
                Collections.sort(filtered, (u1, u2) -> {
                    double spent1 = getMapDouble(totalSpentMap, u1.getId());
                    double spent2 = getMapDouble(totalSpentMap, u2.getId());
                    return Double.compare(spent2, spent1);
                });
            }

            binding.tvCustomerCount.setText(filtered.size() + " khách hàng");
        }

        if (filtered.isEmpty()) {
            binding.rvAdminAccounts.setVisibility(View.GONE);
            binding.tvEmptyAccountsState.setVisibility(View.VISIBLE);
            if (isStaffTabSelected) {
                binding.tvEmptyAccountsState.setText("Chưa có nhân viên nào");
            } else {
                binding.tvEmptyAccountsState.setText("Không tìm thấy khách hàng");
            }
        } else {
            binding.rvAdminAccounts.setVisibility(View.VISIBLE);
            binding.tvEmptyAccountsState.setVisibility(View.GONE);
            adapter.setUsers(filtered, isStaffTabSelected);
        }
    }

    private void showAddEditStaffDialog(User existingStaff) {
        EditText etName = new EditText(this);
        etName.setHint("Họ tên nhân viên");
        etName.setText(existingStaff != null ? existingStaff.getFullName() : "");

        EditText etEmail = new EditText(this);
        etEmail.setHint("Email");
        etEmail.setText(existingStaff != null ? existingStaff.getEmail() : "");
        if (existingStaff != null) etEmail.setEnabled(false);

        EditText etPhone = new EditText(this);
        etPhone.setHint("Số điện thoại");
        etPhone.setText(existingStaff != null ? existingStaff.getPhoneNumber() : "");

        EditText etPassword = new EditText(this);
        etPassword.setHint(existingStaff != null ? "Mật khẩu mới (để trống nếu không đổi)" : "Mật khẩu");

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 30);
        layout.addView(etName);
        layout.addView(etEmail);
        layout.addView(etPhone);
        layout.addView(etPassword);

        new AlertDialog.Builder(this)
                .setTitle(existingStaff == null ? "Thêm nhân viên mới" : "Sửa tài khoản " + existingStaff.getFullName())
                .setView(layout)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String email = etEmail.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();
                    String pwd = etPassword.getText().toString().trim();

                    if (name.isEmpty() || email.isEmpty()) {
                        Toast.makeText(this, "Vui lòng nhập tên và email nhân viên!", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (existingStaff == null) {
                        if (pwd.isEmpty() || pwd.length() < 6) {
                            Toast.makeText(this, "Mật khẩu phải từ 6 ký tự!", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        createStaffAccount(name, email, phone, pwd);
                    } else {
                        existingStaff.setFullName(name);
                        existingStaff.setPhoneNumber(phone);
                        if (!pwd.isEmpty()) {
                            existingStaff.setPassword(pwd);
                        }
                        updateStaffOnFirebase(existingStaff);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void createStaffAccount(String name, String email, String phone, String password) {
        usersRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long maxId = 0;
                for (DataSnapshot child : snapshot.getChildren()) {
                    long idVal = getSnapInt(child, "id");
                    if (idVal > maxId) maxId = idVal;
                }
                long newId = maxId + 1;
                String userKey = String.valueOf(newId);

                Map<String, Object> userMap = new HashMap<>();
                userMap.put("id", newId);
                userMap.put("fullName", name);
                userMap.put("email", email);
                userMap.put("password", password);
                userMap.put("phoneNumber", phone);
                userMap.put("address", "Cửa hàng ShoeStore");
                userMap.put("role", "STAFF");
                userMap.put("locked", false);
                userMap.put("status", "active");
                userMap.put("createdAt", System.currentTimeMillis());

                try {
                    FirebaseOptions options = FirebaseApp.getInstance().getOptions();
                    FirebaseApp secondaryApp;
                    try {
                        secondaryApp = FirebaseApp.getInstance("SecondaryApp");
                    } catch (IllegalStateException e) {
                        secondaryApp = FirebaseApp.initializeApp(AdminAccountsActivity.this, options, "SecondaryApp");
                    }
                    FirebaseAuth secondaryAuth = FirebaseAuth.getInstance(secondaryApp);
                    secondaryAuth.createUserWithEmailAndPassword(email, password)
                            .addOnCompleteListener(task -> {
                                usersRef.child(userKey).setValue(userMap).addOnSuccessListener(aVoid -> {
                                    User staff = new User(name, email, password, phone, "Cửa hàng ShoeStore", "STAFF");
                                    staff.setId((int) newId);
                                    staff.setCreatedAt(System.currentTimeMillis());
                                    userRepository.insert(staff, null);
                                    Toast.makeText(AdminAccountsActivity.this, "Đã thêm nhân viên mới thành công!", Toast.LENGTH_SHORT).show();
                                });
                                secondaryAuth.signOut();
                            });
                } catch (Exception e) {
                    usersRef.child(userKey).setValue(userMap).addOnSuccessListener(aVoid -> {
                        User staff = new User(name, email, password, phone, "Cửa hàng ShoeStore", "STAFF");
                        staff.setId((int) newId);
                        staff.setCreatedAt(System.currentTimeMillis());
                        userRepository.insert(staff, null);
                        Toast.makeText(AdminAccountsActivity.this, "Đã thêm nhân viên mới!", Toast.LENGTH_SHORT).show();
                    });
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(AdminAccountsActivity.this, "Lỗi kết nối Firebase: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateStaffOnFirebase(User user) {
        String userKey = String.valueOf(user.getId());
        usersRef.child(userKey).child("fullName").setValue(user.getFullName());
        usersRef.child(userKey).child("phoneNumber").setValue(user.getPhoneNumber());
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            usersRef.child(userKey).child("password").setValue(user.getPassword());
        }
        userRepository.update(user);
        Toast.makeText(this, "Đã cập nhật thông tin nhân viên", Toast.LENGTH_SHORT).show();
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
            if (val instanceof Number) {
                return ((Number) val).intValue();
            }
            if (val != null) {
                try {
                    return Integer.parseInt(String.valueOf(val));
                } catch (Exception ignored) {}
            }
        }
        try {
            return Integer.parseInt(snap.getKey());
        } catch (Exception ignored) {}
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

    private static int getMapInt(Map<Integer, Integer> map, int key) {
        if (map == null) return 0;
        Integer val = map.get(key);
        return val != null ? val : 0;
    }

    private static long getMapLong(Map<Integer, Long> map, int key) {
        if (map == null) return 0L;
        Long val = map.get(key);
        return val != null ? val : 0L;
    }

    private static double getMapDouble(Map<Integer, Double> map, int key) {
        if (map == null) return 0.0;
        Double val = map.get(key);
        return val != null ? val : 0.0;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (usersRef != null && usersValueEventListener != null) {
            usersRef.removeEventListener(usersValueEventListener);
        }
    }

    class AccountAdapter extends RecyclerView.Adapter<AccountAdapter.AccountViewHolder> {
        private List<User> userList = new ArrayList<>();
        private boolean isStaffMode = true;

        public void setUsers(List<User> users, boolean isStaffMode) {
            this.userList = users != null ? users : new ArrayList<>();
            this.isStaffMode = isStaffMode;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public AccountViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemAdminAccountBinding binding = ItemAdminAccountBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            return new AccountViewHolder(binding);
        }

        @Override
        public void onBindViewHolder(@NonNull AccountViewHolder holder, int position) {
            holder.bind(userList.get(position));
        }

        @Override
        public int getItemCount() {
            return userList.size();
        }

        class AccountViewHolder extends RecyclerView.ViewHolder {
            private final ItemAdminAccountBinding binding;

            public AccountViewHolder(ItemAdminAccountBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            public void bind(User user) {
                String name = user.getFullName() != null && !user.getFullName().isEmpty() ? user.getFullName() : (isStaffMode ? "Nhân viên" : "Khách hàng");
                binding.tvAccountName.setText(name);

                String initial = name.substring(0, 1).toUpperCase(Locale.ROOT);
                binding.tvAvatarLetter.setText(initial);

                // Separate Email & Phone into two distinct lines
                String email = user.getEmail() != null ? user.getEmail().trim() : "";
                String phone = user.getPhoneNumber() != null ? user.getPhoneNumber().trim() : "";

                if (!email.isEmpty()) {
                    binding.tvAccountEmail.setText(email);
                    binding.layoutEmailRow.setVisibility(View.VISIBLE);
                } else {
                    binding.tvAccountEmail.setText("Chưa cập nhật email");
                    binding.layoutEmailRow.setVisibility(View.VISIBLE);
                }

                if (!phone.isEmpty()) {
                    binding.tvAccountPhone.setText(phone);
                    binding.tvAccountPhone.setVisibility(View.VISIBLE);
                } else {
                    binding.tvAccountPhone.setVisibility(View.GONE);
                }

                // Sub Info Line (Registered / Created date & Last purchase)
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                String regDateStr = user.getCreatedAt() > 0 ? sdf.format(new Date(user.getCreatedAt())) : "Chưa cập nhật";

                if (isStaffMode) {
                    // Tab Nhân viên: bỏ "Mua gần nhất", đổi "Đăng ký" thành "Ngày tạo". Nếu createdAt <= 0 thì ẩn hẳn dòng này.
                    if (user.getCreatedAt() > 0) {
                        binding.tvAccountSubInfo.setVisibility(View.VISIBLE);
                        binding.tvAccountSubInfo.setText("Ngày tạo: " + regDateStr);
                    } else {
                        binding.tvAccountSubInfo.setVisibility(View.GONE);
                    }
                } else {
                    // Tab Khách hàng: Giữ nguyên như cũ ("Đăng ký: ... · Mua gần nhất: ...")
                    long lastPurchase = getMapLong(lastPurchaseDateMap, user.getId());
                    String lastPurchaseStr = lastPurchase > 0 ? sdf.format(new Date(lastPurchase)) : "Chưa có đơn hàng";
                    binding.tvAccountSubInfo.setVisibility(View.VISIBLE);
                    binding.tvAccountSubInfo.setText("Đăng ký: " + regDateStr + " · Mua gần nhất: " + lastPurchaseStr);
                }

                // Warning Tag for >= 3 Cancelled/Returned orders
                int cancelReturnCount = getMapInt(cancelReturnCountMap, user.getId());
                if (!isStaffMode && cancelReturnCount >= CustomerDetailActivity.CANCEL_RETURN_WARNING_THRESHOLD) {
                    binding.tvWarningTag.setVisibility(View.VISIBLE);
                    binding.tvWarningTag.setText("⚠️ " + cancelReturnCount + "+ hoàn/hủy");
                } else {
                    binding.tvWarningTag.setVisibility(View.GONE);
                }

                if (user.isLocked()) {
                    binding.tvAccountStatusBadge.setText("Bị khóa");
                    binding.tvAccountStatusBadge.setBackgroundResource(R.drawable.bg_badge_pink);
                    binding.tvAccountStatusBadge.setTextColor(Color.parseColor("#D0343C"));

                    binding.btnToggleLock.setText("Mở khóa");
                    binding.btnToggleLock.setBackgroundResource(R.drawable.bg_btn_admin_black);
                    binding.btnToggleLock.setTextColor(Color.WHITE);
                } else {
                    binding.tvAccountStatusBadge.setText("Hoạt động");
                    binding.tvAccountStatusBadge.setBackgroundResource(R.drawable.bg_badge_green);
                    binding.tvAccountStatusBadge.setTextColor(Color.parseColor("#1E7B3C"));

                    binding.btnToggleLock.setText("Khóa");
                    binding.btnToggleLock.setBackgroundResource(R.drawable.bg_btn_admin_outlined);
                    binding.btnToggleLock.setTextColor(Color.parseColor("#1C1C1E"));
                }

                if (isStaffMode) {
                    binding.btnEditAccount.setVisibility(View.VISIBLE);
                    binding.btnEditAccount.setOnClickListener(v -> showAddEditStaffDialog(user));
                } else {
                    binding.btnEditAccount.setVisibility(View.GONE);
                }

                binding.btnCopyEmailItem.setOnClickListener(v -> {
                    String copyText = !email.isEmpty() ? email : phone;
                    if (!copyText.isEmpty()) {
                        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (clipboard != null) {
                            ClipData clip = ClipData.newPlainText("Contact", copyText);
                            clipboard.setPrimaryClip(clip);
                            Toast.makeText(AdminAccountsActivity.this, "Đã sao chép: " + copyText, Toast.LENGTH_SHORT).show();
                        }
                    }
                });

                binding.btnToggleLock.setOnClickListener(v -> {
                    int currentAdminId = SharedPrefManager.getInstance(AdminAccountsActivity.this).getUserId();
                    if (user.getId() > 0 && user.getId() == currentAdminId) {
                        Toast.makeText(AdminAccountsActivity.this, "Không thể tự khóa tài khoản của chính mình!", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    boolean willLock = !user.isLocked();

                    if (willLock) {
                        View dialogView = LayoutInflater.from(AdminAccountsActivity.this).inflate(R.layout.dialog_return, null);
                        EditText etReason = dialogView.findViewById(R.id.etReason);
                        if (etReason != null) etReason.setHint("Nhập lý do khóa tài khoản (bắt buộc)...");

                        new AlertDialog.Builder(AdminAccountsActivity.this)
                                .setTitle("Khóa tài khoản " + name)
                                .setMessage("Nhập lý do khóa tài khoản khách hàng:")
                                .setView(dialogView)
                                .setPositiveButton("Khóa tài khoản", (dialog, which) -> {
                                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                                    if (reason.isEmpty()) {
                                        Toast.makeText(AdminAccountsActivity.this, "Vui lòng nhập lý do khóa tài khoản!", Toast.LENGTH_SHORT).show();
                                        return;
                                    }

                                    applyLockToUser(user, true, reason, currentAdminId);
                                })
                                .setNegativeButton("Hủy", null)
                                .show();
                    } else {
                        new AlertDialog.Builder(AdminAccountsActivity.this)
                                .setTitle("Mở khóa tài khoản")
                                .setMessage("Bạn có chắc chắn muốn mở khóa tài khoản " + name + "?")
                                .setPositiveButton("Mở khóa", (dialog, which) -> applyLockToUser(user, false, null, currentAdminId))
                                .setNegativeButton("Hủy", null)
                                .show();
                    }
                });

                // Open Customer Detail Screen on Card Click
                if (!isStaffMode) {
                    itemView.setOnClickListener(v -> {
                        Intent intent = new Intent(AdminAccountsActivity.this, CustomerDetailActivity.class);
                        intent.putExtra(CustomerDetailActivity.EXTRA_USER_ID, user.getId());
                        intent.putExtra(CustomerDetailActivity.EXTRA_USER_EMAIL, user.getEmail());
                        startActivity(intent);
                    });
                } else {
                    itemView.setOnClickListener(null);
                }
            }

            private void applyLockToUser(User user, boolean isLock, String reason, int adminId) {
                user.setLocked(isLock);
                user.setStatus(isLock ? "locked" : "active");
                user.setLockReason(reason);

                String userKey = String.valueOf(user.getId());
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

                usersRef.child(userKey).updateChildren(updates);
                userRepository.update(user);

                Toast.makeText(AdminAccountsActivity.this, isLock ? "Đã khóa tài khoản " + user.getFullName() : "Đã mở khóa tài khoản " + user.getFullName(), Toast.LENGTH_SHORT).show();
            }
        }
    }
}