package com.example.shoestore.ui.adapter;

import android.graphics.Color;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.example.shoestore.databinding.ItemOrderBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderDisplayItem;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.model.OrderWithCount;
import com.example.shoestore.model.TrackingItem;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.OrderViewHolder> {
    private final List<OrderDisplayItem> displayList = new ArrayList<>();
    private OnOrderActionListener actionListener;

    public interface OnOrderActionListener {
        void onOrderDetailClick(Order order);
        void onCancelOrderClick(Order order);
        void onTrackOrderClick(Order order);
        void onReviewOrderClick(Order order);
        void onReturnOrderClick(Order order);
        void onReorderClick(Order order, List<OrderDetail> details);
    }

    public OrderAdapter(OnOrderActionListener listener) {
        this.actionListener = listener;
    }

    public void setItems(List<OrderDisplayItem> items) {
        this.displayList.clear();
        if (items != null) {
            this.displayList.addAll(items);
        }
        notifyDataSetChanged();
    }

    public void setOrders(List<OrderWithCount> orders) {
        this.displayList.clear();
        if (orders != null) {
            for (OrderWithCount owc : orders) {
                if (owc != null && owc.getOrder() != null) {
                    this.displayList.add(new OrderDisplayItem(owc.getOrder(), null, null));
                }
            }
        }
        notifyDataSetChanged();
    }

    public void setRawOrders(List<Order> orders) {
        this.displayList.clear();
        if (orders != null) {
            for (Order o : orders) {
                if (o != null) {
                    this.displayList.add(new OrderDisplayItem(o, null, null));
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderBinding binding = ItemOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new OrderViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        holder.bind(displayList.get(position));
    }

    @Override
    public int getItemCount() {
        return displayList.size();
    }

    class OrderViewHolder extends RecyclerView.ViewHolder {
        private final ItemOrderBinding binding;

        public OrderViewHolder(ItemOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(OrderDisplayItem item) {
            if (item == null || item.getOrder() == null) return;

            Order order = item.getOrder();
            List<OrderDetail> details = item.getDetails();
            TrackingItem latestTracking = item.getLatestTracking();

            // 1. Order Code & Order Date
            String code = String.format(Locale.getDefault(), "Đơn #DH%04d", order.getId());
            binding.tvOrderId.setText(code);

            if (order.getOrderDate() > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                binding.tvOrderDateTime.setText(sdf.format(new Date(order.getOrderDate())));
            } else {
                binding.tvOrderDateTime.setText("");
            }

            // 2. Status Badge Styling
            String status = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";
            if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Chờ xác nhận");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_pending_orange);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#8A5A00"));

            } else if ("Đang giao".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Đang giao");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_shipping_red);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#B3121F"));

            } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Đã hoàn thành");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_completed_green);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#0B6B3A"));

            } else if ("Đã hoàn tiền".equalsIgnoreCase(status) || "Đã hoàn trả".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Đã hoàn tiền");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_completed_green);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#0B6B3A"));

            } else if ("Yêu cầu trả hàng".equalsIgnoreCase(status) || "Chờ duyệt".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Yêu cầu trả hàng");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_pending_orange);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#8A5A00"));

            } else if ("Đã chấp nhận".equalsIgnoreCase(status) || "Đã chấp nhận trả".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Đã chấp nhận trả");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_pending_orange);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#8A5A00"));

            } else if ("Đã nhận hàng trả".equalsIgnoreCase(status) || "Đã nhận hàng".equalsIgnoreCase(status)) {
                binding.tvStatusBadge.setText("Đã nhận hàng trả");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_completed_green);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#0B6B3A"));

            } else { // Đã hủy / Từ chối
                binding.tvStatusBadge.setText("Đã hủy");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_cancelled_grey);
                binding.tvStatusBadge.setTextColor(Color.parseColor("#666666"));
            }

            // 3. First Product Summary
            if (details != null && !details.isEmpty()) {
                OrderDetail first = details.get(0);

                String name = first.getProductName() != null && !first.getProductName().trim().isEmpty()
                        ? first.getProductName() : "Giày Sneaker";
                binding.tvProductName.setText(name);

                String size = first.getSize() != null ? first.getSize() : "";
                String color = first.getColor() != null ? first.getColor() : "";
                binding.tvVariantInfo.setText("Size " + size + " | " + color + " · x" + first.getQuantity());

                // Product Image
                String imgUrl = first.getProductImage();
                if (imgUrl != null && !imgUrl.trim().isEmpty()) {
                    Glide.with(binding.ivProduct.getContext())
                            .load(imgUrl)
                            .placeholder(R.drawable.ic_shoe_default)
                            .error(R.drawable.ic_shoe_default)
                            .centerCrop()
                            .into(binding.ivProduct);
                } else {
                    binding.ivProduct.setImageResource(R.drawable.ic_shoe_default);
                }

                // Additional Products Counter
                if (details.size() > 1) {
                    int extraCount = details.size() - 1;
                    binding.tvMoreItems.setText("và " + extraCount + " sản phẩm khác");
                    binding.tvMoreItems.setVisibility(View.VISIBLE);
                } else {
                    binding.tvMoreItems.setVisibility(View.GONE);
                }

            } else {
                binding.tvProductName.setText("Đơn hàng #" + order.getId());
                binding.tvVariantInfo.setText("Thông tin sản phẩm");
                binding.tvMoreItems.setVisibility(View.GONE);
                binding.ivProduct.setImageResource(R.drawable.ic_shoe_default);
            }

            // 4. Total Price
            DecimalFormat df = new DecimalFormat("#,###");
            binding.tvTotalAmount.setText(df.format(order.getTotalAmount()).replace(',', '.') + " ₫");

            // 6. Action Buttons Setup according to status
            binding.btnSubAction.setVisibility(View.VISIBLE);
            binding.btnMainAction.setVisibility(View.VISIBLE);

            if ("Chờ xác nhận".equalsIgnoreCase(status) || "Đang xử lý".equalsIgnoreCase(status)) {
                binding.btnSubAction.setText("Hủy đơn");
                binding.btnSubAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onCancelOrderClick(order);
                });

                binding.btnMainAction.setText("Chi tiết");
                binding.btnMainAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onOrderDetailClick(order);
                });

            } else if ("Đang giao".equalsIgnoreCase(status)) {
                binding.btnSubAction.setText("Theo dõi");
                binding.btnSubAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onTrackOrderClick(order);
                });

                binding.btnMainAction.setText("Chi tiết");
                binding.btnMainAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onOrderDetailClick(order);
                });

            } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                binding.btnSubAction.setText("Mua lại");
                binding.btnSubAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onReorderClick(order, details);
                });

                if (order.isReviewed()) {
                    binding.btnMainAction.setText("Chi tiết");
                    binding.btnMainAction.setOnClickListener(v -> {
                        if (actionListener != null) actionListener.onOrderDetailClick(order);
                    });
                } else {
                    binding.btnMainAction.setText("Đánh giá");
                    binding.btnMainAction.setOnClickListener(v -> {
                        if (actionListener != null) actionListener.onReviewOrderClick(order);
                    });
                }

            } else { // Đã hủy / Từ chối
                binding.btnSubAction.setText("Mua lại");
                binding.btnSubAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onReorderClick(order, details);
                });

                binding.btnMainAction.setText("Chi tiết");
                binding.btnMainAction.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onOrderDetailClick(order);
                });
            }

            // Click entire Card View
            binding.getRoot().setOnClickListener(v -> {
                if (actionListener != null) actionListener.onOrderDetailClick(order);
            });
        }
    }
}
