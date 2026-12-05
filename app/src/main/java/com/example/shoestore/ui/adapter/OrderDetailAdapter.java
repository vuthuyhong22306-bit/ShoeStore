package com.example.shoestore.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.shoestore.databinding.ItemOrderDetailBinding;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.repository.ProductRepository;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OrderDetailAdapter extends RecyclerView.Adapter<OrderDetailAdapter.OrderDetailViewHolder> {
    private List<OrderDetail> details = new ArrayList<>();
    private ProductRepository productRepository;
    private com.example.shoestore.repository.ReviewRepository reviewRepository;
    private LifecycleOwner lifecycleOwner;
    private String orderStatus;
    private int orderId;
    private int currentUserId;
    private OnReviewClickListener reviewClickListener;

    public interface OnReviewClickListener {
        void onReviewClick(OrderDetail detail, String productName);
    }

    public OrderDetailAdapter(ProductRepository productRepository, LifecycleOwner lifecycleOwner) {
        this.productRepository = productRepository;
        this.lifecycleOwner = lifecycleOwner;
    }

    public void setOrderInfo(int orderId, String orderStatus, int currentUserId, com.example.shoestore.repository.ReviewRepository reviewRepo, OnReviewClickListener listener) {
        this.orderId = orderId;
        this.orderStatus = orderStatus;
        this.currentUserId = currentUserId;
        this.reviewRepository = reviewRepo;
        this.reviewClickListener = listener;
        notifyDataSetChanged();
    }

    public void setDetails(List<OrderDetail> details) {
        this.details = details;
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
        private ItemOrderDetailBinding binding;

        public OrderDetailViewHolder(ItemOrderDetailBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(OrderDetail detail) {
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
            
            productRepository.getProductById(detail.getProductId()).observe(lifecycleOwner, product -> {
                if (product != null) {
                    binding.tvProductName.setText(product.getName());
                    String imageUrl = product.getImage();
                    if (imageUrl == null || imageUrl.trim().isEmpty()) {
                        imageUrl = "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=800&q=80";
                    }

                    Glide.with(binding.ivProduct.getContext())
                            .load(imageUrl)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .error(android.R.drawable.ic_menu_report_image)
                            .centerCrop()
                            .into(binding.ivProduct);
                            
                    if (("Hoàn thành".equalsIgnoreCase(orderStatus) || "Đã giao".equalsIgnoreCase(orderStatus) || "Giao hàng thành công".equalsIgnoreCase(orderStatus)) && reviewRepository != null) {
                        binding.btnReview.setVisibility(android.view.View.VISIBLE);
                        reviewRepository.getReviewForOrderItem(currentUserId, detail.getProductId(), orderId).observe(lifecycleOwner, review -> {
                            if (review != null) {
                                binding.btnReview.setText("Xem đánh giá");
                                binding.btnReview.setOnClickListener(null); // Or open review detail
                                binding.btnReview.setEnabled(false); // simple way to prevent re-review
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
                        binding.btnReview.setVisibility(android.view.View.GONE);
                    }
                }
            });

            binding.tvVariant.setText("Size: " + detail.getSize() + " | Màu: " + detail.getColor());
            binding.tvPriceQuantity.setText(formatter.format(detail.getPrice()) + " x " + detail.getQuantity());
            binding.tvSubtotal.setText(formatter.format(detail.getPrice() * detail.getQuantity()));
        }
    }
}
