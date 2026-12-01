package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.shoestore.R;
import com.example.shoestore.database.AppDatabase;
import com.example.shoestore.model.User;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.database.FirebaseDatabase;

public class ChangePasswordActivity extends AppCompatActivity {

    private ImageView btnBack;
    private TextView btnTabRemember;
    private TextView btnTabForgot;
    private LinearLayout layoutRememberMode;
    private LinearLayout layoutForgotMode;

    private EditText etOldPassword;
    private EditText etNewPassword;
    private EditText etConfirmNewPassword;
    private ImageView btnToggleOldPassword;
    private ImageView btnToggleNewPassword;
    private ImageView btnToggleConfirmNewPassword;

    private EditText etEmail;
    private EditText etForgotNewPassword;
    private EditText etForgotConfirmPassword;
    private ImageView btnToggleForgotNewPassword;
    private ImageView btnToggleForgotConfirmPassword;

    private TextView tvErrorMessage;
    private ProgressBar progressBar;
    private TextView btnSubmitChangePassword;

    private boolean isModeRemember = true;
    private boolean isOldPwdVisible = false;
    private boolean isNewPwdVisible = false;
    private boolean isConfirmPwdVisible = false;
    private boolean isForgotNewPwdVisible = false;
    private boolean isForgotConfirmPwdVisible = false;

    private User currentUser;
    private int userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
            Toast.makeText(this, "Vui lòng đăng nhập để đổi mật khẩu", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_change_password);

        userId = SharedPrefManager.getInstance(this).getUserId();
        loadCurrentUserData();

        initViews();
        setupListeners();
    }

    private void loadCurrentUserData() {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AppDatabase db = AppDatabase.getDatabase(getApplicationContext());
            currentUser = db.userDao().getUserByIdDirect(userId);
        });
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnTabRemember = findViewById(R.id.btnTabRemember);
        btnTabForgot = findViewById(R.id.btnTabForgot);
        layoutRememberMode = findViewById(R.id.layoutRememberMode);
        layoutForgotMode = findViewById(R.id.layoutForgotMode);

        etOldPassword = findViewById(R.id.etOldPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmNewPassword = findViewById(R.id.etConfirmNewPassword);
        btnToggleOldPassword = findViewById(R.id.btnToggleOldPassword);
        btnToggleNewPassword = findViewById(R.id.btnToggleNewPassword);
        btnToggleConfirmNewPassword = findViewById(R.id.btnToggleConfirmNewPassword);

        etEmail = findViewById(R.id.etEmail);
        etForgotNewPassword = findViewById(R.id.etForgotNewPassword);
        etForgotConfirmPassword = findViewById(R.id.etForgotConfirmPassword);
        btnToggleForgotNewPassword = findViewById(R.id.btnToggleForgotNewPassword);
        btnToggleForgotConfirmPassword = findViewById(R.id.btnToggleForgotConfirmPassword);

        tvErrorMessage = findViewById(R.id.tvErrorMessage);
        progressBar = findViewById(R.id.progressBar);
        btnSubmitChangePassword = findViewById(R.id.btnSubmitChangePassword);
    }

    private void setupListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        btnTabRemember.setOnClickListener(v -> switchMode(true));
        btnTabForgot.setOnClickListener(v -> switchMode(false));

        btnToggleOldPassword.setOnClickListener(v -> {
            isOldPwdVisible = togglePasswordVisibility(etOldPassword, isOldPwdVisible);
        });
        btnToggleNewPassword.setOnClickListener(v -> {
            isNewPwdVisible = togglePasswordVisibility(etNewPassword, isNewPwdVisible);
        });
        btnToggleConfirmNewPassword.setOnClickListener(v -> {
            isConfirmPwdVisible = togglePasswordVisibility(etConfirmNewPassword, isConfirmPwdVisible);
        });

        btnToggleForgotNewPassword.setOnClickListener(v -> {
            isForgotNewPwdVisible = togglePasswordVisibility(etForgotNewPassword, isForgotNewPwdVisible);
        });
        btnToggleForgotConfirmPassword.setOnClickListener(v -> {
            isForgotConfirmPwdVisible = togglePasswordVisibility(etForgotConfirmPassword, isForgotConfirmPwdVisible);
        });

        btnSubmitChangePassword.setOnClickListener(v -> performPasswordChange());
    }

    private boolean togglePasswordVisibility(EditText editText, boolean isCurrentlyVisible) {
        if (editText == null) return false;
        if (isCurrentlyVisible) {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        } else {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        }
        editText.setSelection(editText.getText().length());
        return !isCurrentlyVisible;
    }

    private void switchMode(boolean rememberMode) {
        isModeRemember = rememberMode;
        showError("");

        if (rememberMode) {
            btnTabRemember.setBackgroundResource(R.drawable.bg_tab_selected);
            btnTabRemember.setTextColor(Color.WHITE);
            btnTabRemember.setTypeface(null, android.graphics.Typeface.BOLD);

            btnTabForgot.setBackground(null);
            btnTabForgot.setTextColor(Color.parseColor("#666666"));
            btnTabForgot.setTypeface(null, android.graphics.Typeface.NORMAL);

            layoutRememberMode.setVisibility(View.VISIBLE);
            layoutForgotMode.setVisibility(View.GONE);
        } else {
            btnTabForgot.setBackgroundResource(R.drawable.bg_tab_selected);
            btnTabForgot.setTextColor(Color.WHITE);
            btnTabForgot.setTypeface(null, android.graphics.Typeface.BOLD);

            btnTabRemember.setBackground(null);
            btnTabRemember.setTextColor(Color.parseColor("#666666"));
            btnTabRemember.setTypeface(null, android.graphics.Typeface.NORMAL);

            layoutForgotMode.setVisibility(View.VISIBLE);
            layoutRememberMode.setVisibility(View.GONE);
        }
    }

    private void performPasswordChange() {
        showError("");

        String currentPwdInDb = currentUser != null ? currentUser.getPassword() : null;
        String currentEmailInDb = currentUser != null ? currentUser.getEmail() : SharedPrefManager.getInstance(this).getUserEmail();

        if (isModeRemember) {
            String oldPwd = etOldPassword.getText().toString().trim();
            String newPwd = etNewPassword.getText().toString().trim();
            String confirmPwd = etConfirmNewPassword.getText().toString().trim();

            if (oldPwd.isEmpty()) {
                showError("Vui lòng nhập mật khẩu hiện tại");
                return;
            }
            if (currentPwdInDb != null && !currentPwdInDb.equals(oldPwd)) {
                showError("Mật khẩu hiện tại không chính xác");
                return;
            }
            if (newPwd.isEmpty()) {
                showError("Vui lòng nhập mật khẩu mới");
                return;
            }
            if (newPwd.length() < 6) {
                showError("Mật khẩu mới phải có ít nhất 6 ký tự");
                return;
            }
            if (newPwd.equals(oldPwd)) {
                showError("Mật khẩu mới phải khác mật khẩu hiện tại");
                return;
            }
            if (!newPwd.equals(confirmPwd)) {
                showError("Nhập lại mật khẩu mới không khớp");
                return;
            }

            saveNewPassword(newPwd);

        } else {
            String inputEmail = etEmail.getText().toString().trim();
            String newPwd = etForgotNewPassword.getText().toString().trim();
            String confirmPwd = etForgotConfirmPassword.getText().toString().trim();

            if (inputEmail.isEmpty()) {
                showError("Vui lòng nhập email đăng ký tài khoản");
                return;
            }
            if (currentEmailInDb == null || !currentEmailInDb.equalsIgnoreCase(inputEmail)) {
                showError("Email không khớp với tài khoản đang đăng nhập");
                return;
            }
            if (newPwd.isEmpty()) {
                showError("Vui lòng nhập mật khẩu mới");
                return;
            }
            if (newPwd.length() < 6) {
                showError("Mật khẩu mới phải có ít nhất 6 ký tự");
                return;
            }
            if (!newPwd.equals(confirmPwd)) {
                showError("Nhập lại mật khẩu mới không khớp");
                return;
            }

            saveNewPassword(newPwd);
        }
    }

    private void saveNewPassword(String newPassword) {
        setLoading(true);

        // Update Firebase Realtime Database
        FirebaseDatabase.getInstance()
                .getReference("users")
                .child(String.valueOf(userId))
                .child("password")
                .setValue(newPassword)
                .addOnSuccessListener(aVoid -> {
                    // Update Room Database
                    AppDatabase.databaseWriteExecutor.execute(() -> {
                        AppDatabase db = AppDatabase.getDatabase(getApplicationContext());
                        User user = db.userDao().getUserByIdDirect(userId);
                        if (user != null) {
                            user.setPassword(newPassword);
                            db.userDao().update(user);
                        }

                        runOnUiThread(() -> {
                            setLoading(false);
                            Toast.makeText(ChangePasswordActivity.this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    });
                })
                .addOnFailureListener(e -> {
                    runOnUiThread(() -> {
                        setLoading(false);
                        showError("Lỗi cập nhật mật khẩu trên Firebase: " + e.getMessage());
                    });
                });
    }

    private void showError(String message) {
        if (tvErrorMessage != null) {
            if (message != null && !message.isEmpty()) {
                tvErrorMessage.setText(message);
                tvErrorMessage.setVisibility(View.VISIBLE);
            } else {
                tvErrorMessage.setVisibility(View.GONE);
            }
        }
    }

    private void setLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        if (btnSubmitChangePassword != null) {
            btnSubmitChangePassword.setEnabled(!isLoading);
            btnSubmitChangePassword.setAlpha(isLoading ? 0.6f : 1.0f);
        }
    }
}
