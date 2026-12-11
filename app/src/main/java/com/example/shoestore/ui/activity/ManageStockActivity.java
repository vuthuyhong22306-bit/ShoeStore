package com.example.shoestore.ui.activity;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.shoestore.databinding.ActivityManageStockBinding;
import com.example.shoestore.repository.ProductRepository;
import com.example.shoestore.ui.adapter.StockAdapter;

public class ManageStockActivity extends AppCompatActivity {
    private ActivityManageStockBinding binding;
    private ProductRepository productRepository;
    private StockAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityManageStockBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Quản lý tồn kho");
        }

        productRepository = new ProductRepository(getApplication());
        adapter = new StockAdapter(productRepository);
        binding.rvStock.setAdapter(adapter);

        productRepository.getAllProducts().observe(this, products -> {
            if (products != null) {
                adapter.setProducts(products);
            }
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
