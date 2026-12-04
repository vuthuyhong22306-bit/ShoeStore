package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Coupon;
import com.example.shoestore.repository.CouponRepository;
import com.example.shoestore.ui.adapter.CouponAdapter;
import com.example.shoestore.utils.SharedPrefManager;

import java.util.ArrayList;
import java.util.List;

public class CustomerDiscountsActivity extends AppCompatActivity implements CouponAdapter.OnCouponClickListener {

    private ImageView btnBack;
    private RecyclerView rvDiscounts;
    private View layoutEmpty;

    private CouponRepository couponRepository;
    private CouponAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
            Toast.makeText(this, "Vui lòng đăng nhập để xem mã giảm giá", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_customer_discounts);

        btnBack = findViewById(R.id.btnBack);
        rvDiscounts = findViewById(R.id.rvDiscounts);
        layoutEmpty = findViewById(R.id.layoutEmpty);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        adapter = new CouponAdapter(this);
        if (rvDiscounts != null) {
            rvDiscounts.setAdapter(adapter);
        }

        couponRepository = new CouponRepository();
        couponRepository.listenCoupons(new CouponRepository.OnCouponsLoadedListener() {
            @Override
            public void onLoaded(List<Coupon> coupons) {
                List<Coupon> availableList = new ArrayList<>();
                if (coupons != null) {
                    for (Coupon c : coupons) {
                        if (c != null && c.isAvailable()) {
                            availableList.add(c);
                        }
                    }
                }

                if (!availableList.isEmpty()) {
                    adapter.setCoupons(availableList, "");
                    if (rvDiscounts != null) rvDiscounts.setVisibility(View.VISIBLE);
                    if (layoutEmpty != null) layoutEmpty.setVisibility(View.GONE);
                } else {
                    adapter.setCoupons(null, "");
                    if (rvDiscounts != null) rvDiscounts.setVisibility(View.GONE);
                    if (layoutEmpty != null) layoutEmpty.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(String message) {
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onCouponClick(Coupon coupon) {
        if (coupon == null) return;
        Toast.makeText(this, "Đã chọn mã " + coupon.getCode() + ". Sử dụng mã này khi Thanh toán!", Toast.LENGTH_SHORT).show();
    }
}
