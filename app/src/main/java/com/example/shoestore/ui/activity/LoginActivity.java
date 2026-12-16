package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.shoestore.R;
import com.example.shoestore.model.CartItem;
import com.example.shoestore.model.User;
import com.example.shoestore.repository.CartRepository;
import com.example.shoestore.repository.FavoriteRepository;
import com.example.shoestore.repository.UserRepository;
import com.example.shoestore.utils.GuestDataManager;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * Activity Dang nhap duy nhat cho tat ca vai tro (Admin, Nhan vien, Khach hang).
 */
public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_TARGET_ACTION = "EXTRA_TARGET_ACTION";
    public static final String EXTRA_TARGET_TAB = "EXTRA_TARGET_TAB";

    private View btnBack;
    private EditText etAccount;
    private EditText etPassword;
    private ImageView btnTogglePassword;
    private CheckBox cbRememberMe;
    private TextView tvForgotPassword;
    private View btnLogin;
    private ProgressBar progressBar;
    private TextView tvGoToRegister;

    private boolean isPasswordVisible = false;
    private UserRepository userRepository;
    private String targetAction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Kiem tra neu da dang nhap tu truoc
        SharedPrefManager pref = SharedPrefManager.getInstance(this);
        if (pref.isLoggedIn()) {
            navigateByRole(pref.getUserRole());
            finish();
            return;
        }

        setContentView(R.layout.activity_login);

        targetAction = getIntent().getStringExtra(EXTRA_TARGET_ACTION);
        userRepository = new UserRepository(getApplication());

        initViews();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        etAccount = findViewById(R.id.etAccount);
        etPassword = findViewById(R.id.etPassword);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);
        cbRememberMe = findViewById(R.id.cbRememberMe);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progressBar = findViewById(R.id.progressBar);
        tvGoToRegister = findViewById(R.id.tvGoToRegister);
    }

    private void setupListeners() {
        Runnable goBack = () -> {
            Intent intent = new Intent(LoginActivity.this, CustomerMainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        };

        if (btnBack != null) btnBack.setOnClickListener(v -> goBack.run());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack.run();
            }
        });

        btnTogglePassword.setOnClickListener(v -> {
            if (isPasswordVisible) {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                isPasswordVisible = false;
            } else {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                isPasswordVisible = true;
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        tvForgotPassword.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, ForgotPasswordActivity.class);
            startActivity(intent);
        });

        btnLogin.setOnClickListener(v -> performLogin());

        tvGoToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, CustomerRegisterActivity.class);
            startActivity(intent);
        });
    }

    private void showForgotPasswordDialog() {
        EditText etResetEmail = new EditText(this);
        etResetEmail.setHint("Nhập địa chỉ Email của bạn");
        etResetEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etResetEmail.setPadding(50, 40, 50, 40);

        String currentAccountInput = etAccount != null ? etAccount.getText().toString().trim() : "";
        if (android.util.Patterns.EMAIL_ADDRESS.matcher(currentAccountInput).matches()) {
            etResetEmail.setText(currentAccountInput);
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Đặt lại mật khẩu")
                .setMessage("Vui lòng nhập Email đã đăng ký để nhận liên kết đặt lại mật khẩu từ Firebase:")
                .setView(etResetEmail)
                .setPositiveButton("Gửi Email", (dialog, which) -> {
                    String email = etResetEmail.getText().toString().trim();
                    if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(LoginActivity.this, "Vui lòng nhập địa chỉ Email hợp lệ!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setLoading(true);
                    com.google.firebase.auth.FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                            .addOnSuccessListener(aVoid -> {
                                setLoading(false);
                                Toast.makeText(LoginActivity.this, "Đã gửi email đặt lại mật khẩu đến " + email + ". Vui lòng kiểm tra hộp thư của bạn!", Toast.LENGTH_LONG).show();
                            })
                            .addOnFailureListener(e -> {
                                setLoading(false);
                                Toast.makeText(LoginActivity.this, "Không thể gửi email đặt lại mật khẩu: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private android.os.Handler loginTimeoutHandler;
    private Runnable loginTimeoutRunnable;
    private boolean isLoginCompleted = false;

    private void performLogin() {
        String account = etAccount.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (account.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ tên đăng nhập/SĐT/Email và mật khẩu", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        isLoginCompleted = false;

        if (loginTimeoutHandler == null) {
            loginTimeoutHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        if (loginTimeoutRunnable != null) {
            loginTimeoutHandler.removeCallbacks(loginTimeoutRunnable);
        }

        loginTimeoutRunnable = () -> {
            if (!isLoginCompleted) {
                isLoginCompleted = true;
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Kết nối chậm hoặc không có phản hồi từ mạng. Vui lòng thử lại!", Toast.LENGTH_LONG).show();
            }
        };
        loginTimeoutHandler.postDelayed(loginTimeoutRunnable, 15000);

        try {
            checkRealtimeDatabaseLogin(account, password);
        } catch (Exception e) {
            Log.e("LoginActivity", "Error starting login flow", e);
            cancelTimeoutAndFinishLogin();
            Toast.makeText(this, "Lỗi đăng nhập: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void cancelTimeoutAndFinishLogin() {
        isLoginCompleted = true;
        if (loginTimeoutHandler != null && loginTimeoutRunnable != null) {
            loginTimeoutHandler.removeCallbacks(loginTimeoutRunnable);
        }
        runOnUiThread(() -> setLoading(false));
    }

    private void checkRealtimeDatabaseLogin(String account, String password) {
        if (isLoginCompleted) return;
        try {
            DatabaseReference usersRef = FirebaseDatabase.getInstance().getReference("users");
            usersRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (isLoginCompleted) return;
                    boolean wrongPasswordFound = false;
                    try {
                        if (snapshot.exists()) {
                            for (DataSnapshot child : snapshot.getChildren()) {
                                String email = getSnapString(child, "email", "mail", "userEmail");
                                String phone = getSnapString(child, "phoneNumber", "phone", "sdt", "soDienThoai", "mobile");
                                String username = getSnapString(child, "username", "uname", "account", "user_name", "tenDangNhap");
                                String fullName = getSnapString(child, "fullName", "name", "ten");
                                String dbPassword = getSnapString(child, "password", "pwd", "pass", "matKhau");
                                String role = getSnapString(child, "role", "userRole", "vaiTro", "type");
                                String status = getSnapString(child, "status");
                                boolean isLocked = getSnapBoolean(child, "locked", "isLocked", "disabled", "khoa") || "locked".equalsIgnoreCase(status);
                                int dbId = getSnapInt(child, "id");

                                boolean isMatchAccount = isMatchingAccount(account, email, phone, username, fullName);

                                if (isMatchAccount) {
                                    if (dbPassword != null && dbPassword.equals(password)) {
                                        if (isLocked) {
                                            cancelTimeoutAndFinishLogin();
                                            String lockReason = getSnapString(child, "lockReason", "lyDoKhoa", "reason");
                                            String lockMsg = "Tài khoản của bạn đã bị khóa. Lý do: " + (lockReason != null && !lockReason.trim().isEmpty() ? lockReason : "Chưa cập nhật");
                                            Toast.makeText(LoginActivity.this, lockMsg, Toast.LENGTH_LONG).show();
                                            return;
                                        }

                                        String finalRole = resolveRole(role, email, username);
                                        User user = new User(
                                                fullName != null && !fullName.isEmpty() ? fullName : account,
                                                email != null ? email : "",
                                                password,
                                                phone != null ? phone : account,
                                                getSnapString(child, "address") != null ? getSnapString(child, "address") : "Việt Nam",
                                                finalRole
                                        );
                                        if (dbId > 0) user.setId(dbId);
                                        user.setLocked(false);
                                        user.setGender(getSnapString(child, "gender", "gioiTinh"));
                                        user.setDateOfBirth(getSnapString(child, "dateOfBirth", "dob", "ngaySinh"));

                                        lazyMigrateToFirebaseAuth(email, password);
                                        saveLoginLogToFirebase(account, finalRole);
                                        onLoginSuccess(user, finalRole);
                                        return;
                                    } else {
                                        wrongPasswordFound = true;
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        Log.e("LoginActivity", "Error parsing Realtime DB snapshot", e);
                    }

                    checkFirestoreLogin(account, password, wrongPasswordFound);
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    if (isLoginCompleted) return;
                    Log.e("LoginActivity", "Realtime DB cancelled: " + error.getMessage());
                    checkFirestoreLogin(account, password, false);
                }
            });
        } catch (Exception e) {
            Log.e("LoginActivity", "Error accessing Realtime DB", e);
            checkFirestoreLogin(account, password, false);
        }
    }

    private void checkFirestoreLogin(String account, String password, boolean prevWrongPasswordFound) {
        if (isLoginCompleted) return;
        try {
            FirebaseFirestore.getInstance().collection("users").get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        if (isLoginCompleted) return;
                        boolean wrongPasswordFound = prevWrongPasswordFound;
                        try {
                            if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                                for (com.google.firebase.firestore.QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                                    String email = doc.getString("email");
                                    String phone = doc.getString("phoneNumber");
                                    if (phone == null) phone = doc.getString("phone");
                                    String username = doc.getString("username");
                                    if (username == null) username = doc.getString("account");
                                    String fullName = doc.getString("fullName");
                                    if (fullName == null) fullName = doc.getString("name");
                                    String dbPassword = doc.getString("password");
                                    if (dbPassword == null) dbPassword = doc.getString("pwd");
                                    String role = doc.getString("role");
                                    Boolean isLockedObj = doc.getBoolean("locked");
                                    if (isLockedObj == null) isLockedObj = doc.getBoolean("isLocked");
                                    boolean isLocked = Boolean.TRUE.equals(isLockedObj);
                                    Long idLong = doc.getLong("id");
                                    int dbId = idLong != null ? idLong.intValue() : 0;

                                    boolean isMatchAccount = isMatchingAccount(account, email, phone, username, fullName);
                                    if (isMatchAccount) {
                                        if (dbPassword != null && dbPassword.equals(password)) {
                                            if (isLocked) {
                                                cancelTimeoutAndFinishLogin();
                                                Toast.makeText(LoginActivity.this, "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ Quản trị viên.", Toast.LENGTH_LONG).show();
                                                return;
                                            }

                                            String finalRole = resolveRole(role, email, username);
                                            User user = new User(
                                                    fullName != null && !fullName.isEmpty() ? fullName : account,
                                                    email != null ? email : "",
                                                    password,
                                                    phone != null ? phone : account,
                                                    doc.getString("address") != null ? doc.getString("address") : "Việt Nam",
                                                    finalRole
                                            );
                                            if (dbId > 0) user.setId(dbId);
                                            user.setLocked(false);

                                            lazyMigrateToFirebaseAuth(email, password);
                                            saveLoginLogToFirebase(account, finalRole);
                                            onLoginSuccess(user, finalRole);
                                            return;
                                        } else {
                                            wrongPasswordFound = true;
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            Log.e("LoginActivity", "Error parsing Firestore doc", e);
                        }

                        checkFirebaseAuthLogin(account, password, wrongPasswordFound);
                    })
                    .addOnFailureListener(e -> {
                        if (isLoginCompleted) return;
                        Log.e("LoginActivity", "Firestore get failed: " + e.getMessage());
                        checkFirebaseAuthLogin(account, password, prevWrongPasswordFound);
                    });
        } catch (Exception e) {
            Log.e("LoginActivity", "Error accessing Firestore", e);
            checkFirebaseAuthLogin(account, password, prevWrongPasswordFound);
        }
    }

    private void checkFirebaseAuthLogin(String account, String password, boolean prevWrongPasswordFound) {
        if (isLoginCompleted) return;
        try {
            if (android.util.Patterns.EMAIL_ADDRESS.matcher(account).matches() && password.length() >= 6) {
                com.google.firebase.auth.FirebaseAuth.getInstance()
                        .signInWithEmailAndPassword(account, password)
                        .addOnSuccessListener(authResult -> {
                            if (isLoginCompleted) return;
                            com.google.firebase.auth.FirebaseUser fUser = authResult.getUser();
                            String email = fUser != null && fUser.getEmail() != null ? fUser.getEmail() : account;
                            String role = resolveRole(null, email, account);

                            User user = new User(
                                    fUser != null && fUser.getDisplayName() != null ? fUser.getDisplayName() : account,
                                    email,
                                    password,
                                    "",
                                    "Việt Nam",
                                    role
                            );
                            saveLoginLogToFirebase(account, role);
                            onLoginSuccess(user, role);
                        })
                        .addOnFailureListener(e -> {
                            if (isLoginCompleted) return;
                            checkHardcodedOrRoomFallback(account, password, prevWrongPasswordFound);
                        });
            } else {
                checkHardcodedOrRoomFallback(account, password, prevWrongPasswordFound);
            }
        } catch (Exception e) {
            Log.e("LoginActivity", "Error in FirebaseAuth login", e);
            checkHardcodedOrRoomFallback(account, password, prevWrongPasswordFound);
        }
    }

    private void checkHardcodedOrRoomFallback(String account, String password, boolean prevWrongPasswordFound) {
        if (isLoginCompleted) return;

        try {
            if (("admin".equalsIgnoreCase(account) || "admin@shoestore.com".equalsIgnoreCase(account)) && "123456".equals(password)) {
                User adminUser = new User("Quản trị viên", account, password, "0123456789", "Hà Nội", "ADMIN");
                adminUser.setId(1);
                saveLoginLogToFirebase(account, "ADMIN");
                onLoginSuccess(adminUser, "ADMIN");
                return;
            }

            if (("Nhanvien1".equalsIgnoreCase(account) || "staff@shoestore.com".equalsIgnoreCase(account)) && "123123".equals(password)) {
                User staffUser = new User("Nguyễn Văn Staff", "staff@shoestore.com", password, "0987654321", "TP. HCM", "STAFF");
                staffUser.setId(2);
                saveLoginLogToFirebase(account, "STAFF");
                onLoginSuccess(staffUser, "STAFF");
                return;
            }

            userRepository.loginCustomer(account, password, new UserRepository.OnUserResultCallback() {
                @Override
                public void onResult(User user) {
                    runOnUiThread(() -> {
                        if (isLoginCompleted) return;
                        if (user.isLocked()) {
                            cancelTimeoutAndFinishLogin();
                            Toast.makeText(LoginActivity.this, "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ Quản trị viên.", Toast.LENGTH_LONG).show();
                        } else {
                            lazyMigrateToFirebaseAuth(user.getEmail(), password);
                            onLoginSuccess(user, user.getRole());
                        }
                    });
                }

                @Override
                public void onError(String message) {
                    runOnUiThread(() -> {
                        if (isLoginCompleted) return;
                        cancelTimeoutAndFinishLogin();
                        if (prevWrongPasswordFound) {
                            Toast.makeText(LoginActivity.this, "Mật khẩu không chính xác! Vui lòng kiểm tra lại.", Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(LoginActivity.this, "Tài khoản chưa đăng ký hoặc thông tin không chính xác!", Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
        } catch (Exception e) {
            Log.e("LoginActivity", "Error in hardcoded/room fallback", e);
            runOnUiThread(() -> {
                if (!isLoginCompleted) {
                    cancelTimeoutAndFinishLogin();
                    if (prevWrongPasswordFound) {
                        Toast.makeText(LoginActivity.this, "Mật khẩu không chính xác! Vui lòng kiểm tra lại.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(LoginActivity.this, "Lỗi đăng nhập: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
    }

    private boolean isMatchingAccount(String input, String email, String phone, String username, String fullName) {
        if (input == null || input.trim().isEmpty()) return false;
        String cleanInput = input.trim().toLowerCase();

        if (email != null && email.trim().equalsIgnoreCase(cleanInput)) return true;
        if (username != null && username.trim().equalsIgnoreCase(cleanInput)) return true;
        if (fullName != null && fullName.trim().equalsIgnoreCase(cleanInput)) return true;

        if (phone != null) {
            String cleanPhone = phone.replaceAll("[^0-9]", "");
            String inputPhone = cleanInput.replaceAll("[^0-9]", "");
            if (!cleanPhone.isEmpty() && !inputPhone.isEmpty()) {
                if (cleanPhone.equals(inputPhone) || (cleanPhone.length() >= 9 && inputPhone.endsWith(cleanPhone))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String resolveRole(String role, String email, String username) {
        if (role != null && !role.trim().isEmpty()) {
            return role.trim().toUpperCase();
        }
        if (email != null) {
            if ("admin@shoestore.com".equalsIgnoreCase(email.trim())) return "ADMIN";
            if ("staff@shoestore.com".equalsIgnoreCase(email.trim())) return "STAFF";
        }
        if (username != null) {
            if ("admin".equalsIgnoreCase(username.trim())) return "ADMIN";
            if ("nhanvien1".equalsIgnoreCase(username.trim())) return "STAFF";
        }
        return "CUSTOMER";
    }

    private void lazyMigrateToFirebaseAuth(String email, String password) {
        if (email == null || email.trim().isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            return;
        }
        if (password == null || password.length() < 6) return;

        com.google.firebase.auth.FirebaseAuth mAuth = com.google.firebase.auth.FirebaseAuth.getInstance();
        mAuth.signInWithEmailAndPassword(email.trim(), password).addOnFailureListener(e -> {
            if (e instanceof com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                mAuth.createUserWithEmailAndPassword(email.trim(), password)
                        .addOnSuccessListener(authResult -> Log.d("LazyMigrate", "Lazy migrated user to FirebaseAuth: " + email))
                        .addOnFailureListener(err -> Log.e("LazyMigrate", "Lazy migration failed: " + err.getMessage()));
            }
        });
    }

    private void onLoginSuccess(User user, String role) {
        userRepository.syncUserFromFirebase(user, new UserRepository.OnUserResultCallback() {
            @Override
            public void onResult(User syncedUser) {
                runOnUiThread(() -> {
                    cancelTimeoutAndFinishLogin();
                    completeLoginFlow(syncedUser, role);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    cancelTimeoutAndFinishLogin();
                    completeLoginFlow(user, role);
                });
            }
        });
    }

    private void completeLoginFlow(User user, String role) {
        boolean rememberMe = cbRememberMe != null && cbRememberMe.isChecked();
        SharedPrefManager.getInstance(LoginActivity.this).userLogin(user, rememberMe);

        if ("ADMIN".equalsIgnoreCase(role) || "STAFF".equalsIgnoreCase(role) || "EMPLOYEE".equalsIgnoreCase(role) || "NHANVIEN".equalsIgnoreCase(role)) {
            setLoading(false);
            Toast.makeText(LoginActivity.this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
            navigateByRole(role);
            finish();
            return;
        }

        processCustomerPendingAction(user);
    }

    private void processCustomerPendingAction(User user) {
        setLoading(false);
        Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();

        GuestDataManager guestPref = GuestDataManager.getInstance(this);
        String action = guestPref.getPendingAction();
        String returnDest = guestPref.getReturnDestination();
        int productId = guestPref.getPendingProductId();
        String size = guestPref.getPendingSize();
        String color = guestPref.getPendingColor();
        int quantity = guestPref.getPendingQuantity();
        double price = guestPref.getPendingPrice();

        guestPref.clearPendingAction();

        Intent intent;
        if ("ADD_TO_CART".equalsIgnoreCase(action) && productId > 0) {
            CartRepository cartRepository = new CartRepository(getApplication());
            CartItem newItem = new CartItem(user.getId(), productId, size, color, quantity);
            cartRepository.addToCart(newItem, 9999, null);

            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_cart);
        } else if ("BUY_NOW".equalsIgnoreCase(action) && productId > 0) {
            Intent mainIntent = new Intent(this, CustomerMainActivity.class);
            mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(mainIntent);

            intent = new Intent(this, CheckoutActivity.class);
            intent.putExtra(CheckoutActivity.EXTRA_MODE, CheckoutActivity.MODE_BUY_NOW);
            intent.putExtra(CheckoutActivity.EXTRA_PRODUCT_ID, productId);
            intent.putExtra(CheckoutActivity.EXTRA_SIZE, size);
            intent.putExtra(CheckoutActivity.EXTRA_COLOR, color);
            intent.putExtra(CheckoutActivity.EXTRA_QUANTITY, quantity);
            intent.putExtra(CheckoutActivity.EXTRA_PRICE, price);
            startActivity(intent);
            finish();
            return;
        } else if ("TOGGLE_FAVORITE".equalsIgnoreCase(action) && productId > 0) {
            FavoriteRepository favoriteRepository = new FavoriteRepository(getApplication());
            favoriteRepository.toggleFavorite(user.getId(), productId);

            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_favorites);
        } else if ("CHAT_SUPPORT".equalsIgnoreCase(action)) {
            Intent mainIntent = new Intent(this, CustomerMainActivity.class);
            mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(mainIntent);

            intent = new Intent(this, ChatActivity.class);
            if (productId > 0) {
                intent.putExtra(ChatActivity.EXTRA_PRODUCT_ID, productId);
                intent.putExtra(ChatActivity.EXTRA_PRODUCT_PRICE, price);
            }
            startActivity(intent);
            finish();
            return;
        } else if ("NAV_CART".equalsIgnoreCase(action)) {
            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_cart);
        } else if ("NAV_FAVORITES".equalsIgnoreCase(action)) {
            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_favorites);
        } else if ("NAV_ORDERS".equalsIgnoreCase(action) || "ORDERS".equalsIgnoreCase(returnDest)) {
            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_orders);
        } else if ("NAV_ACCOUNT".equalsIgnoreCase(action) || "ACCOUNT".equalsIgnoreCase(returnDest)) {
            intent = new Intent(this, CustomerMainActivity.class);
            intent.putExtra(EXTRA_TARGET_TAB, R.id.nav_account);
        } else {
            intent = new Intent(this, CustomerMainActivity.class);
        }

        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void navigateByRole(String role) {
        int pendingOrderId = getIntent().getIntExtra("ORDER_ID", -1);
        if (pendingOrderId > 0) {
            Intent detailIntent = new Intent(this, OrderDetailActivity.class);
            detailIntent.putExtra("ORDER_ID", pendingOrderId);
            startActivity(detailIntent);
            finish();
            return;
        }

        Intent intent;
        if ("ADMIN".equalsIgnoreCase(role)) {
            intent = new Intent(this, AdminMainActivity.class);
        } else if ("STAFF".equalsIgnoreCase(role) || "EMPLOYEE".equalsIgnoreCase(role) || "NHANVIEN".equalsIgnoreCase(role)) {
            intent = new Intent(this, StaffMainActivity.class);
        } else {
            intent = new Intent(this, CustomerMainActivity.class);
            if (targetAction != null && !targetAction.isEmpty()) {
                intent.putExtra(EXTRA_TARGET_ACTION, targetAction);
            }
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void setLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        if (btnLogin != null) {
            btnLogin.setEnabled(!isLoading);
            btnLogin.setAlpha(isLoading ? 0.6f : 1.0f);
        }
        if (etAccount != null) etAccount.setEnabled(!isLoading);
        if (etPassword != null) etPassword.setEnabled(!isLoading);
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
        try {
            return Integer.parseInt(snap.getKey());
        } catch (Exception ignored) {}
        return 0;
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

    private void saveLoginLogToFirebase(String username, String role) {
        try {
            Map<String, Object> logData = new HashMap<>();
            logData.put("username", username);
            logData.put("role", role);
            logData.put("login_time", System.currentTimeMillis());
            logData.put("status", "SUCCESS");
            logData.put("device_model", Build.MODEL);

            FirebaseDatabase.getInstance().getReference("login_logs").push().setValue(logData);
            FirebaseFirestore.getInstance().collection("login_logs").add(logData);
        } catch (Exception e) {
            Log.e("LoginActivity", "Error saving log to Firebase: " + e.getMessage());
        }
    }
}
