package com.example.shoestore.ui.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.shoestore.R;
import com.example.shoestore.databinding.FragmentStaffOrdersBinding;
import com.example.shoestore.model.Order;
import com.example.shoestore.repository.NotificationRepository;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.ui.activity.CustomerMainActivity;
import com.example.shoestore.ui.activity.NotificationActivity;
import com.example.shoestore.ui.activity.OrderDetailActivity;
import com.example.shoestore.ui.activity.StaffChatListActivity;
import com.example.shoestore.ui.adapter.StaffOrderAdapter;
import com.example.shoestore.utils.ImageUtils;
import com.example.shoestore.utils.SharedPrefManager;

import java.util.ArrayList;
import java.util.List;

public class StaffOrdersFragment extends Fragment implements StaffOrderAdapter.OnOrderActionListener {
    private FragmentStaffOrdersBinding binding;
    private OrderRepository orderRepository;
    private StaffOrderAdapter adapter;
    private List<Order> allOrdersList = new ArrayList<>();
    private String selectedStatusFilter = "Tất cả";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStaffOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getActivity() == null) return;

        orderRepository = new OrderRepository(getActivity().getApplication());
        adapter = new StaffOrderAdapter(this);
        binding.rvStaffOrders.setAdapter(adapter);

        // Display Staff Greeting
        String staffName = SharedPrefManager.getInstance(getContext()).getUserName();
        if (staffName != null && !staffName.isEmpty()) {
            binding.tvStaffGreeting.setText("Xin chào, " + staffName);
        } else {
            binding.tvStaffGreeting.setText("Xin chào, Nguyễn Văn Staff");
        }

        // Header Logout Action
        binding.btnLogoutHeader.setOnClickListener(v -> performLogout());

        // Notification Bell Action & Unread Badge
        View btnStaffNotif = view.findViewById(R.id.btnStaffNotification);
        TextView tvStaffNotifBadge = view.findViewById(R.id.tvStaffNotifBadge);

        if (btnStaffNotif != null) {
            btnStaffNotif.setOnClickListener(v -> {
                Intent intent = new Intent(getContext(), NotificationActivity.class);
                startActivity(intent);
            });
        }

        View btnStaffChat = view.findViewById(R.id.btnStaffChat);
        TextView tvStaffChatBadge = view.findViewById(R.id.tvStaffChatBadge);
        if (btnStaffChat != null) {
            btnStaffChat.setOnClickListener(v -> {
                Intent intent = new Intent(getContext(), StaffChatListActivity.class);
                startActivity(intent);
            });
        }

        // Realtime Staff Unread Chat Counter
        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("chats")
                .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        int totalUnread = 0;
                        if (snapshot.exists()) {
                            for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                                Integer unread = child.child("unreadForStaff").getValue(Integer.class);
                                if (unread != null && unread > 0) {
                                    totalUnread += unread;
                                }
                            }
                        }
                        if (tvStaffChatBadge != null) {
                            if (totalUnread > 0) {
                                tvStaffChatBadge.setVisibility(View.VISIBLE);
                                tvStaffChatBadge.setText(totalUnread > 99 ? "99+" : String.valueOf(totalUnread));
                            } else {
                                tvStaffChatBadge.setVisibility(View.GONE);
                            }
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
                });

        NotificationRepository notifRepo = new NotificationRepository(getActivity().getApplication());
        String currentUserIdStr = String.valueOf(SharedPrefManager.getInstance(getContext()).getUserId());
        String currentRoleStr = SharedPrefManager.getInstance(getContext()).getUserRole();

        notifRepo.getUnreadCountForUser(currentUserIdStr, currentRoleStr).observe(getViewLifecycleOwner(), unreadCount -> {
            if (tvStaffNotifBadge != null) {
                if (unreadCount != null && unreadCount > 0) {
                    tvStaffNotifBadge.setText(String.valueOf(unreadCount));
                    tvStaffNotifBadge.setVisibility(View.VISIBLE);
                } else {
                    tvStaffNotifBadge.setVisibility(View.GONE);
                }
            }
        });

        // Observe All Orders from Database
        orderRepository.getAllOrders().observe(getViewLifecycleOwner(), orders -> {
            allOrdersList = orders != null ? orders : new ArrayList<>();
            updateStatistics(allOrdersList);
            applyStatusFilter();
        });

        // Filter Chips Listener
        setupFilterChips();

        // Quick Stock Update Action
        binding.btnUpdateStockQuick.setOnClickListener(v -> showQuickStockUpdateDialog());
    }

    private void updateStatistics(List<Order> orders) {
        int pending = 0;
        int shipping = 0;
        int returns = 0;

        for (Order o : orders) {
            String st = o.getStatus() != null ? o.getStatus().trim() : "";
            if ("Chờ xác nhận".equalsIgnoreCase(st) || "Đang xử lý".equalsIgnoreCase(st) || o.isPendingBillCheck()) pending++;
            else if ("Đang giao".equalsIgnoreCase(st)) shipping++;
            else if (Order.isReturnPending(st)) returns++;
        }

        binding.tvStatPendingCount.setText(String.valueOf(pending));
        binding.tvStatShippingCount.setText(String.valueOf(shipping));
        binding.tvStatReturnsCount.setText(String.valueOf(returns));
    }

    private void setupFilterChips() {
        binding.chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipPendingBill)) {
                selectedStatusFilter = "Chờ kiểm tra bill";
            } else if (checkedIds.contains(R.id.chipPending)) {
                selectedStatusFilter = "Chờ xác nhận";
            } else if (checkedIds.contains(R.id.chipShipping)) {
                selectedStatusFilter = "Đang giao";
            } else if (checkedIds.contains(R.id.chipCompleted)) {
                selectedStatusFilter = "Đã hoàn thành";
            } else if (checkedIds.contains(R.id.chipReturned)) {
                selectedStatusFilter = "Yêu cầu trả hàng";
            } else {
                selectedStatusFilter = "Tất cả";
            }
            applyStatusFilter();
        });
    }

    private boolean isReturnOrderStatus(String st) {
        if (st == null) return false;
        String s = st.trim();
        return "Yêu cầu trả hàng".equalsIgnoreCase(s) ||
               "Chờ duyệt".equalsIgnoreCase(s) ||
               "Đã chấp nhận".equalsIgnoreCase(s) ||
               "Đã chấp nhận trả".equalsIgnoreCase(s) ||
               "Đã nhận hàng trả".equalsIgnoreCase(s) ||
               "Đã nhận hàng".equalsIgnoreCase(s) ||
               "Đã hoàn tiền".equalsIgnoreCase(s) ||
               "Đã hoàn trả".equalsIgnoreCase(s) ||
               "Từ chối".equalsIgnoreCase(s) ||
               "Đã từ chối".equalsIgnoreCase(s);
    }

    private void applyStatusFilter() {
        List<Order> filtered = new ArrayList<>();
        if ("Tất cả".equals(selectedStatusFilter)) {
            filtered.addAll(allOrdersList);
        } else if ("Chờ kiểm tra bill".equals(selectedStatusFilter)) {
            for (Order o : allOrdersList) {
                if (o.isPendingBillCheck()) {
                    filtered.add(o);
                }
            }
        } else {
            for (Order o : allOrdersList) {
                String st = o.getStatus() != null ? o.getStatus().trim() : "";
                if ("Yêu cầu trả hàng".equalsIgnoreCase(selectedStatusFilter)) {
                    if (isReturnOrderStatus(st)) {
                        filtered.add(o);
                    }
                } else if (selectedStatusFilter.equalsIgnoreCase(st) ||
                    ("Chờ xác nhận".equalsIgnoreCase(selectedStatusFilter) && "Đang xử lý".equalsIgnoreCase(st))) {
                    filtered.add(o);
                }
            }
        }

        adapter.setOrders(filtered);

        if (filtered.isEmpty()) {
            binding.rvStaffOrders.setVisibility(View.GONE);
            binding.layoutEmptyOrders.setVisibility(View.VISIBLE);
        } else {
            binding.rvStaffOrders.setVisibility(View.VISIBLE);
            binding.layoutEmptyOrders.setVisibility(View.GONE);
        }

        // Hide "Tồn kho theo Size / Màu" card on specific tabs
        if (binding != null && binding.cardStockSummary != null) {
            if ("Chờ xác nhận".equalsIgnoreCase(selectedStatusFilter) ||
                "Chờ kiểm tra bill".equalsIgnoreCase(selectedStatusFilter) ||
                "Đang giao".equalsIgnoreCase(selectedStatusFilter) ||
                "Yêu cầu trả hàng".equalsIgnoreCase(selectedStatusFilter)) {
                binding.cardStockSummary.setVisibility(View.GONE);
            } else {
                binding.cardStockSummary.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    public void onViewBill(Order order) {
        if (order == null || order.getBillImageUrl() == null || order.getBillImageUrl().trim().isEmpty()) {
            Toast.makeText(getContext(), "Không tải được bill", Toast.LENGTH_SHORT).show();
            return;
        }

        if (getContext() == null) return;
        android.app.Dialog fullDialog = new android.app.Dialog(getContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_full_image, null);
        fullDialog.setContentView(dialogView);

        ImageView ivFullImage = dialogView.findViewById(R.id.ivFullImage);
        ProgressBar pbFullLoading = dialogView.findViewById(R.id.pbFullLoading);
        ImageView btnCloseFullImage = dialogView.findViewById(R.id.btnCloseFullImage);

        if (btnCloseFullImage != null) {
            btnCloseFullImage.setOnClickListener(v -> fullDialog.dismiss());
        }

        ImageUtils.loadBillImage(getContext(), order.getBillImageUrl(), ivFullImage, pbFullLoading);

        fullDialog.show();
    }

    @Override
    public void onConfirmPayment(Order order) {
        if (getContext() == null || order == null) return;

        String staffName = SharedPrefManager.getInstance(getContext()).getUserName();

        new AlertDialog.Builder(getContext())
                .setTitle("Xác nhận thanh toán")
                .setMessage("Xác nhận đã nhận tiền chuyển khoản cho đơn hàng #DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId()) + "?")
                .setPositiveButton("Xác nhận đã nhận tiền", (dialog, which) -> {
                    orderRepository.confirmPaymentWithTransaction(order, staffName, new OrderRepository.OnPaymentActionResultListener() {
                        @Override
                        public void onSuccess() {
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() ->
                                        Toast.makeText(getContext(), "Đã xác nhận nhận tiền cho đơn #" + order.getId() + "!", Toast.LENGTH_SHORT).show());
                            }
                        }

                        @Override
                        public void onError(String message) {
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() ->
                                        Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show());
                            }
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onRejectBill(Order order, String reason) {
        if (getContext() == null || order == null) return;

        String staffName = SharedPrefManager.getInstance(getContext()).getUserName();

        orderRepository.rejectBillWithTransaction(order, reason, staffName, new OrderRepository.OnPaymentActionResultListener() {
            @Override
            public void onSuccess() {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() ->
                            Toast.makeText(getContext(), "Đã từ chối bill cho đơn #" + order.getId() + "!", Toast.LENGTH_SHORT).show());
                }
            }

            @Override
            public void onError(String message) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() ->
                            Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show());
                }
            }
        });
    }

    @Override
    public void onConfirmOrder(Order order) {
        if (getContext() == null || order == null) return;

        if (order.isBankTransferWithBill() && !order.isPaymentConfirmed()) {
            Toast.makeText(getContext(), "Đơn chuyển khoản chưa được xác nhận thanh toán! Vui lòng kiểm tra và xác nhận bill trước khi đổi trạng thái.", Toast.LENGTH_LONG).show();
            return;
        }

        String currentSt = order.getStatus() != null ? order.getStatus().trim() : "Chờ xác nhận";

        if ("Yêu cầu trả hàng".equalsIgnoreCase(currentSt) || "Chờ duyệt".equalsIgnoreCase(currentSt)) {
            orderRepository.acceptReturnOrder(order, () -> {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(getContext(), "Đã chấp nhận yêu cầu trả hàng!", Toast.LENGTH_SHORT).show();
                        applyStatusFilter();
                    });
                }
            });
            return;
        } else if ("Đã chấp nhận".equalsIgnoreCase(currentSt) || "Đã chấp nhận trả".equalsIgnoreCase(currentSt)) {
            orderRepository.confirmReceivedReturnGoods(order, () -> {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> Toast.makeText(getContext(), "Đã xác nhận nhận hàng trả & cộng lại tồn kho!", Toast.LENGTH_LONG).show());
                }
            });
            return;
        } else if ("Đã nhận hàng trả".equalsIgnoreCase(currentSt) || "Đã nhận hàng".equalsIgnoreCase(currentSt)) {
            orderRepository.confirmRefund(order, () -> {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(getContext(), "Đã hoàn tất thủ tục hoàn tiền!", Toast.LENGTH_SHORT).show();
                        applyStatusFilter();
                    });
                }
            });
            return;
        }

        String nextStatus = "Đang giao";
        String message = "Cửa hàng đã xác nhận, đang đóng gói";
        String defaultDesc = "Nhân viên xác nhận và đóng gói đơn hàng";

        if ("Đang giao".equalsIgnoreCase(currentSt)) {
            nextStatus = "Đã hoàn thành";
            message = "Giao hàng thành công";
            defaultDesc = "Đơn hàng đã được giao thành công";
        }

        final String targetStatus = nextStatus;
        final String trackingMsg = message;
        final String defaultDescFinal = defaultDesc;

        new AlertDialog.Builder(getContext())
                .setTitle("Cập nhật đơn hàng #DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId()))
                .setMessage("Chuyển trạng thái sang: " + targetStatus)
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    order.setStatus(targetStatus);
                    orderRepository.updateOrderStatus(order, trackingMsg, defaultDescFinal);
                    Toast.makeText(getContext(), "Đã cập nhật đơn hàng #" + order.getId() + " sang " + targetStatus, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onRejectOrder(Order order, String reason) {
        if (getContext() == null || order == null) return;

        String reasonTrimmed = reason != null ? reason.trim() : "";
        if (reasonTrimmed.isEmpty()) {
            Toast.makeText(getContext(), "Vui lòng nhập lý do từ chối!", Toast.LENGTH_SHORT).show();
            return;
        }

        String currentSt = order.getStatus() != null ? order.getStatus().trim() : "";
        if (isReturnOrderStatus(currentSt)) {
            orderRepository.rejectReturnOrder(order, reasonTrimmed, () -> {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(getContext(), "Đã từ chối yêu cầu trả hàng!", Toast.LENGTH_SHORT).show();
                        applyStatusFilter();
                    });
                }
            });
        } else {
            order.setStatus("Đã từ chối");
            order.setCancelReason(reasonTrimmed);
            order.setCancelTime(System.currentTimeMillis());
            orderRepository.updateOrderStatus(order, "Đơn hàng đã bị từ chối", "Lý do: " + reasonTrimmed);
            Toast.makeText(getContext(), "Đã từ chối đơn hàng #" + order.getId(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onOrderClick(Order order) {
        Intent intent = new Intent(getContext(), OrderDetailActivity.class);
        intent.putExtra("ORDER_ID", order.getId());
        startActivity(intent);
    }

    private void showQuickStockUpdateDialog() {
        if (getContext() == null) return;
        EditText etStock = new EditText(getContext());
        etStock.setHint("Nhập số lượng tồn kho mới");
        etStock.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(getContext())
                .setTitle("Cập nhật tồn kho")
                .setMessage("Nhập số lượng sản phẩm tồn kho mới cho cửa hàng:")
                .setView(etStock)
                .setPositiveButton("Cập nhật", (dialog, which) -> {
                    String val = etStock.getText().toString().trim();
                    if (!val.isEmpty()) {
                        binding.tvStockItem1.setText(val + " đôi");
                        Toast.makeText(getContext(), "Cập nhật tồn kho thành công!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void performLogout() {
        if (getContext() == null) return;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.msg_confirm_logout_title)
                .setMessage(R.string.msg_confirm_logout_staff)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    SharedPrefManager.getInstance(getContext()).logout();
                    Intent intent = new Intent(getContext(), CustomerMainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
