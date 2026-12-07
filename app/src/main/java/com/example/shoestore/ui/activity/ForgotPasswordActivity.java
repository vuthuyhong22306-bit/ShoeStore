package com.example.shoestore.ui.activity;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.shoestore.R;
import com.example.shoestore.database.AppDatabase;
import com.example.shoestore.model.User;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ImageView btnBack;
    private EditText etEmail;
    private EditText etNewPassword;
    private EditText etConfirmPassword;
    private ImageView btnToggleNewPassword;
    private ImageView btnToggleConfirmPassword;
    private TextView tvErrorMessage;
    private ProgressBar progressBar;
    private TextView btnSubmit;

    private boolean isNewPwdVisible = false;
    private boolean isConfirmPwdVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        btnBack = findViewById(R.id.btnBack);
        etEmail = findViewById(R.id.etEmail);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnToggleNewPassword = findViewById(R.id.btnToggleNewPassword);
        btnToggleConfirmPassword = findViewById(R.id.btnToggleConfirmPassword);
        tvErrorMessage = findViewById(R.id.tvErrorMessage);
        progressBar = findViewById(R.id.progressBar);
        btnSubmit = findViewById(R.id.btnSubmit);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        btnToggleNewPassword.setOnClickListener(v -> {
            isNewPwdVisible = togglePasswordVisibility(etNewPassword, isNewPwdVisible);
        });

        btnToggleConfirmPassword.setOnClickListener(v -> {
            isConfirmPwdVisible = togglePasswordVisibility(etConfirmPassword, isConfirmPwdVisible);
        });

        btnSubmit.setOnClickListener(v -> performPasswordReset());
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

    private void performPasswordReset() {
        showError("");

        String email = etEmail.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Vui lòng nhập địa chỉ email hợp lệ!");
            return;
        }

        if (newPassword.isEmpty()) {
            showError("Vui lòng nhập mật khẩu mới!");
            return;
        }

        if (newPassword.length() < 6) {
            showError("Mật khẩu mới phải có ít nhất 6 ký tự!");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            showError("Mật khẩu nhập lại không khớp!");
            return;
        }

        setLoading(true);

        // Find user by email in Firebase Realtime Database
        DatabaseReference usersRef = FirebaseDatabase.getInstance().getReference("users");
        usersRef.orderByChild("email").equalTo(email).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists() && snapshot.getChildrenCount() > 0) {
                    DataSnapshot userSnap = snapshot.getChildren().iterator().next();
                    String userKey = userSnap.getKey();
                    if (userKey != null) {
                        usersRef.child(userKey).child("password").setValue(newPassword).addOnSuccessListener(aVoid -> {
                            // Also update local Room DB
                            AppDatabase.databaseWriteExecutor.execute(() -> {
                                AppDatabase db = AppDatabase.getDatabase(getApplicationContext());
                                User dbUser = db.userDao().getUserByEmail(email);
                                if (dbUser != null) {
                                    dbUser.setPassword(newPassword);
                                    db.userDao().update(dbUser);
                                }

                                runOnUiThread(() -> {
                                    setLoading(false);
                                    Toast.makeText(ForgotPasswordActivity.this, "Đặt lại mật khẩu thành công! Vui lòng đăng nhập.", Toast.LENGTH_LONG).show();
                                    finish();
                                });
                            });
                        }).addOnFailureListener(e -> {
                            runOnUiThread(() -> {
                                setLoading(false);
                                showError("Lỗi cập nhật mật khẩu: " + e.getMessage());
                            });
                        });
                    } else {
                        setLoading(false);
                        showError("Không tìm thấy tài khoản với email này!");
                    }
                } else {
                    setLoading(false);
                    showError("Email chưa được đăng ký trong hệ thống!");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                setLoading(false);
                showError("Lỗi kết nối Firebase: " + error.getMessage());
            }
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
        if (btnSubmit != null) {
            btnSubmit.setEnabled(!isLoading);
            btnSubmit.setAlpha(isLoading ? 0.6f : 1.0f);
        }
    }
}
