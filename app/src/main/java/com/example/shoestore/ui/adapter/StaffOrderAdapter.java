package com.example.shoestore.ui.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ItemStaffOrderBinding;
import com.example.shoestore.model.Order;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StaffOrderAdapter extends RecyclerView.Adapter<StaffOrderAdapter.StaffOrderViewHolder> {

    public interface OnOrderActionListener {
        void onConfirmOrder(Order order);
        void onRejectOrder(Order order, String reason);
        void onOrderClick(Order order);
        void onViewBill(Order order);
        void onConfirmPayment(Order order);
        void onRejectBill(Order order, String reason);
    }

    private List<Order> orderList = new ArrayList<>();
    private OnOrderActionListener listener;

    public StaffOrderAdapter(OnOrderActionListener listener) {
        this.listener = listener;
    }

    public void setOrders(List<Order> orders) {
        this.orderList.clear();
        if (orders != null) {
            this.orderList.addAll(orders);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StaffOrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemStaffOrderBinding binding = ItemStaffOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new StaffOrderViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffOrderViewHolder holder, int position) {
        holder.bind(orderList.get(position));
    }

    @Override
    public int getItemCount() {
        return orderList.size();
    }

    class StaffOrderViewHolder extends RecyclerView.ViewHolder {
        private ItemStaffOrderBinding binding;

        public StaffOrderViewHolder(ItemStaffOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Order order) {
            if (order == null) return;

            binding.tvOrderCode.setText("Đơn #DH" + String.format(Locale.getDefault(), "%04d", order.getId()));
            binding.tvOrderStatus.setText(order.getStatus());

            String st = order.getStatus() != null ? order.getStatus().trim() : "";

            // Customer Summary
            String customerName = order.getReceiverName() != null ? order.getReceiverName() : "Khách hàng";
            String paymentMethod = order.getPaymentMethod() != null ? order.getPaymentMethod() : "COD";
            binding.tvCustomerSummary.setText(customerName + " - " + paymentMethod);

            // Total Price
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
            binding.tvOrderTotal.setText(formatter.format(order.getTotalAmount()));

            // Payment Status Badge & Bill Button logic for Bank Transfer orders
            if (order.isBankTransferWithBill()) {
                binding.btnViewBill.setVisibility(View.VISIBLE);
                binding.tvPaymentStatusBadge.setVisibility(View.VISIBLE);

                binding.btnViewBill.setOnClickListener(v -> {
                    if (listener != null) listener.onViewBill(order);
                });

                if (order.isPendingBillCheck()) {
                    binding.tvPaymentStatusBadge.setText("Chờ kiểm tra bill");
                    binding.tvPaymentStatusBadge.setBackgroundColor(Color.parseColor("#1AE65100"));
                    binding.tvPaymentStatusBadge.setTextColor(Color.parseColor("#E65100"));
                } else if (order.isBillRejected()) {
                    binding.tvPaymentStatusBadge.setText("Bill bị từ chối");
                    binding.tvPaymentStatusBadge.setBackgroundColor(Color.parseColor("#1AD32F2F"));
                    binding.tvPaymentStatusBadge.setTextColor(Color.parseColor("#D32F2F"));
                } else if (order.isPaymentConfirmed()) {
                    binding.tvPaymentStatusBadge.setText("Đã thanh toán");
                    binding.tvPaymentStatusBadge.setBackgroundColor(Color.parseColor("#1A2E7D32"));
                    binding.tvPaymentStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
                } else {
                    binding.tvPaymentStatusBadge.setVisibility(View.GONE);
                }
            } else {
                binding.tvPaymentStatusBadge.setVisibility(View.GONE);
                binding.btnViewBill.setVisibility(View.GONE);
            }

            // Order Status Badge styling
            if ("Đang xử lý".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#E65100"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1AE65100"));
            } else if ("Chờ xác nhận".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#E5192C"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1AE5192C"));
            } else if ("Đang giao".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#1565C0"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1A1565C0"));
            } else if ("Đã hoàn thành".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#2E7D32"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1A2E7D32"));
            } else if ("Yêu cầu trả hàng".equalsIgnoreCase(st) || "Chờ duyệt".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#D32F2F"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1AD32F2F"));
            } else if ("Đã chấp nhận".equalsIgnoreCase(st) || "Đã chấp nhận trả".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setText("Đã chấp nhận trả");
                binding.tvOrderStatus.setTextColor(Color.parseColor("#E65100"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1AE65100"));
            } else if ("Đã nhận hàng trả".equalsIgnoreCase(st) || "Đã nhận hàng".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setText("Đã nhận hàng trả");
                binding.tvOrderStatus.setTextColor(Color.parseColor("#1565C0"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1A1565C0"));
            } else if ("Đã hoàn tiền".equalsIgnoreCase(st) || "Đã hoàn trả".equalsIgnoreCase(st)) {
                binding.tvOrderStatus.setText("Đã hoàn tiền");
                binding.tvOrderStatus.setTextColor(Color.parseColor("#2E7D32"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1A2E7D32"));
            } else {
                binding.tvOrderStatus.setTextColor(Color.parseColor("#757575"));
                binding.tvOrderStatus.setBackgroundColor(Color.parseColor("#1A757575"));
            }

            // Action Buttons logic
            if (order.isBankTransferWithBill() && order.isPendingBillCheck()) {
                // State: Pending Bill Check for Bank Transfer
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.VISIBLE);

                binding.btnConfirm.setText("Xác nhận đã nhận tiền");
                binding.btnReject.setText("Từ chối bill");
                binding.btnReject.setVisibility(View.VISIBLE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmPayment(order);
                });

                binding.btnReject.setOnClickListener(v -> promptRejectBill(order));

            } else if (order.isBankTransferWithBill() && order.isBillRejected()) {
                // State: Bill Rejected by Staff -> Waiting for Customer to re-upload
                binding.tvStockNotice.setText("⏳ Chờ khách gửi lại bill");
                binding.tvStockNotice.setTextColor(Color.parseColor("#E65100"));
                binding.tvStockNotice.setVisibility(View.VISIBLE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.GONE);

            } else if ("Chờ xác nhận".equalsIgnoreCase(st) || "Đang xử lý".equalsIgnoreCase(st)) {
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.VISIBLE);
                binding.btnConfirm.setText("Xác nhận");
                binding.btnReject.setText("Từ chối");
                binding.btnReject.setVisibility(View.VISIBLE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmOrder(order);
                });

                binding.btnReject.setOnClickListener(v -> {
                    Context context = binding.getRoot().getContext();
                    new AlertDialog.Builder(context)
                            .setTitle("Xác nhận từ chối")
                            .setMessage("Bạn có chắc chắn muốn từ chối đơn hàng #" + order.getId() + " này không?")
                            .setPositiveButton("Từ chối đơn", (dialog, which) -> {
                                if (listener != null) listener.onRejectOrder(order, "Cửa hàng từ chối đơn hàng");
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                });

            } else if ("Đang giao".equalsIgnoreCase(st)) {
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.VISIBLE);
                binding.btnConfirm.setText("Hoàn thành");
                binding.btnReject.setVisibility(View.GONE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmOrder(order);
                });

            } else if ("Yêu cầu trả hàng".equalsIgnoreCase(st) || "Chờ duyệt".equalsIgnoreCase(st)) {
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.VISIBLE);
                binding.etRejectReason.setText("");
                binding.layoutActionButtons.setVisibility(View.VISIBLE);
                binding.btnConfirm.setText("Chấp nhận");
                binding.btnReject.setText("Từ chối");
                binding.btnReject.setVisibility(View.VISIBLE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmOrder(order);
                });

                binding.btnReject.setOnClickListener(v -> {
                    String reason = binding.etRejectReason.getText().toString().trim();
                    if (reason.isEmpty()) {
                        binding.etRejectReason.setError("Vui lòng nhập lý do từ chối");
                        Toast.makeText(binding.getRoot().getContext(), "Vui lòng nhập lý do từ chối!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (listener != null) listener.onRejectOrder(order, reason);
                });

            } else if ("Đã chấp nhận".equalsIgnoreCase(st) || "Đã chấp nhận trả".equalsIgnoreCase(st)) {
                binding.tvStockNotice.setVisibility(View.VISIBLE);
                binding.tvStockNotice.setText("💡 Tồn kho sẽ được cộng lại tự động khi nhận hàng");
                binding.tvStockNotice.setTextColor(Color.parseColor("#2E7D32"));
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.VISIBLE);
                binding.btnConfirm.setText("Xác nhận đã nhận hàng trả");
                binding.btnReject.setVisibility(View.GONE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmOrder(order);
                });

            } else if ("Đã nhận hàng trả".equalsIgnoreCase(st) || "Đã nhận hàng".equalsIgnoreCase(st)) {
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.VISIBLE);
                binding.btnConfirm.setText("Xác nhận hoàn tiền");
                binding.btnReject.setVisibility(View.GONE);

                binding.btnConfirm.setOnClickListener(v -> {
                    if (listener != null) listener.onConfirmOrder(order);
                });

            } else {
                binding.tvStockNotice.setVisibility(View.GONE);
                binding.etRejectReason.setVisibility(View.GONE);
                binding.layoutActionButtons.setVisibility(View.GONE);
            }

            // Card Click Event
            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onOrderClick(order);
            });
        }

        private void promptRejectBill(Order order) {
            Context context = binding.getRoot().getContext();
            View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_return, null);
            EditText etReason = dialogView.findViewById(R.id.etReason);
            if (etReason != null) {
                etReason.setHint("Nhập lý do từ chối bill thanh toán (bắt buộc)...");
            }

            new AlertDialog.Builder(context)
                    .setTitle("Từ chối bill thanh toán")
                    .setMessage("Vui lòng nhập lý do từ chối bill cho đơn #DH" + String.format(Locale.getDefault(), "%04d", order.getId()) + ":")
                    .setView(dialogView)
                    .setPositiveButton("Từ chối bill", (dialog, which) -> {
                        String reason = etReason != null ? etReason.getText().toString().trim() : "";
                        if (reason.isEmpty()) {
                            Toast.makeText(context, "Vui lòng nhập lý do từ chối!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (listener != null) listener.onRejectBill(order, reason);
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        }
    }
}
