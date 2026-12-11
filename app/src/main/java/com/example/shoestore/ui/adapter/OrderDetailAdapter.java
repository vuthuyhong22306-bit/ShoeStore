package com.example.shoestore.ui.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.example.shoestore.databinding.ItemOrderDetailBinding;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.repository.ProductRepository;
import com.example.shoestore.ui.activity.ProductDetailActivity;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class OrderDetailAdapter extends RecyclerView.Adapter<OrderDetailAdapter.OrderDetailViewHolder> {
    private List<OrderDetail> details = new ArrayList<>();
    private final ProductRepository productRepository;
    private com.example.shoestore.repository.ReviewRepository reviewRepository;
    private final LifecycleOwner lifecycleOwner;
    private String orderStatus;
    private int orderId;
    private int currentUserId;
    private String userRole;
    private OnReviewClickListener reviewClickListener;

    public interface OnReviewClickListener {
        void onReviewClick(OrderDetail detail, String productName);
    }

    public OrderDetailAdapter(ProductRepository productRepository, LifecycleOwner lifecycleOwner) {
        this.productRepository = productRepository;
        this.lifecycleOwner = lifecycleOwner;
    }

    public void setOrderInfo(int orderId, String orderStatus, int currentUserId, String userRole, com.example.shoestore.repository.ReviewRepository reviewRepo, OnReviewClickListener listener) {
        this.orderId = orderId;
        this.orderStatus = orderStatus;
        this.currentUserId = currentUserId;
        this.userRole = userRole;
        this.reviewRepository = reviewRepo;
        this.reviewClickListener = listener;
        notifyDataSetChanged();
    }

    public void setDetails(List<OrderDetail> details) {
        this.details.clear();
        if (details != null) {
            this.details.addAll(details);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderDetailViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderDetailBinding binding = ItemOrderDetailBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new OrderDetailViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderDetailViewHolder holder, int position) {
        holder.bind(details.get(position));
    }

    @Override
    public int getItemCount() {
        return details.size();
    }

    class OrderDetailViewHolder extends RecyclerView.ViewHolder {
        private final ItemOrderDetailBinding binding;

        public OrderDetailViewHolder(ItemOrderDetailBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(OrderDetail detail) {
            DecimalFormat df = new DecimalFormat("#,###");

            // Set size | color variant
            String sizeStr = detail.getSize() != null ? detail.getSize() : "";
            String colorStr = detail.getColor() != null ? detail.getColor() : "";
            binding.tvVariant.setText("Size: " + sizeStr + " | Màu: " + colorStr);

            // Format price & quantity
            String priceFormatted = df.format(detail.getPrice()).replace(',', '.') + " ₫";
            binding.tvPriceQuantity.setText(priceFormatted + " x " + detail.getQuantity());

            // Format subtotal
            double subtotal = detail.getPrice() * detail.getQuantity();
            binding.tvSubtotal.setText(df.format(subtotal).replace(',', '.') + " ₫");

            // Product name & image binding with snapshot fallback
            String storedName = detail.getProductName();
            String storedImg = detail.getProductImage();

            if (storedName != null && !storedName.trim().isEmpty()) {
                binding.tvProductName.setText(storedName);
            }

            if (storedImg != null && !storedImg.trim().isEmpty()) {
                Glide.with(binding.ivProduct.getContext())
                        .load(storedImg)
                        .placeholder(R.drawable.ic_shoe_default)
                        .error(R.drawable.ic_shoe_default)
                        .centerCrop()
                        .into(binding.ivProduct);
            } else {
                Glide.with(binding.ivProduct.getContext())
                        .load(R.drawable.ic_shoe_default)
                        .into(binding.ivProduct);
            }

            // Also observe Product database as fallback / update if original product exists
            if (detail.getProductId() > 0) {
                productRepository.getProductById(detail.getProductId()).observe(lifecycleOwner, product -> {
                    if (product != null) {
                        if (storedName == null || storedName.trim().isEmpty()) {
                            binding.tvProductName.setText(product.getName());
                        }
                        if (storedImg == null || storedImg.trim().isEmpty()) {
                            String imgUrl = product.getImage();
                            if (imgUrl != null && !imgUrl.trim().isEmpty()) {
                                Glide.with(binding.ivProduct.getContext())
                                        .load(imgUrl)
                                        .placeholder(R.drawable.ic_shoe_default)
                                        .error(R.drawable.ic_shoe_default)
                                        .centerCrop()
                                        .into(binding.ivProduct);
                            }
                        }

                        // Check Review status if order is completed (ONLY FOR CUSTOMERS)
                        boolean isStaffOrAdmin = "ADMIN".equalsIgnoreCase(userRole) || "STAFF".equalsIgnoreCase(userRole);
                        if (!isStaffOrAdmin && ("Hoàn thành".equalsIgnoreCase(orderStatus) || "Đã hoàn thành".equalsIgnoreCase(orderStatus) || "Đã giao".equalsIgnoreCase(orderStatus)) && reviewRepository != null) {
                            binding.btnReview.setVisibility(View.VISIBLE);
                            reviewRepository.getReviewForOrderItem(currentUserId, detail.getProductId(), orderId).observe(lifecycleOwner, review -> {
                                if (review != null) {
                                    binding.btnReview.setText("Xem đánh giá");
                                    binding.btnReview.setEnabled(false);
                                    binding.btnReview.setAlpha(0.5f);
                                } else {
                                    binding.btnReview.setText("Đánh giá");
                                    binding.btnReview.setEnabled(true);
                                    binding.btnReview.setAlpha(1.0f);
                                    binding.btnReview.setOnClickListener(v -> {
                                        if (reviewClickListener != null) {
                                            reviewClickListener.onReviewClick(detail, product.getName());
                                        }
                                    });
                                }
                            });
                        } else {
                            binding.btnReview.setVisibility(View.GONE);
                        }
                    }
                });
            }

            // Item click opens ProductDetailActivity
            binding.getRoot().setOnClickListener(v -> {
                if (detail.getProductId() > 0) {
                    Context context = binding.getRoot().getContext();
                    Intent intent = new Intent(context, ProductDetailActivity.class);
                    intent.putExtra("PRODUCT_ID", detail.getProductId());
                    context.startActivity(intent);
                }
            });
        }
    }
}
