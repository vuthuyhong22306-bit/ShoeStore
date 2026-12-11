package com.example.shoestore.ui.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.example.shoestore.ui.activity.ChatActivity;
import com.example.shoestore.ui.activity.NotificationActivity;
import com.example.shoestore.ui.activity.OrderDetailActivity;
import com.example.shoestore.ui.activity.StaffChatListActivity;
import com.example.shoestore.ui.activity.CustomerMainActivity;
import com.example.shoestore.ui.adapter.StaffOrderAdapter;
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
            String st = o.getStatus();
            if ("Chờ xác nhận".equalsIgnoreCase(st) || "Đang xử lý".equalsIgnoreCase(st)) pending++;
            else if ("Đang giao".equalsIgnoreCase(st)) shipping++;
            else if ("Yêu cầu trả hàng".equalsIgnoreCase(st) || "Từ chối".equalsIgnoreCase(st)) returns++;
        }

        binding.tvStatPendingCount.setText(String.valueOf(pending));
        binding.tvStatShippingCount.setText(String.valueOf(shipping));
        binding.tvStatReturnsCount.setText(String.valueOf(returns));
    }

    private void setupFilterChips() {
        binding.chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipPending)) {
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

    private void applyStatusFilter() {
        List<Order> filtered = new ArrayList<>();
        if ("Tất cả".equals(selectedStatusFilter)) {
            filtered.addAll(allOrdersList);
        } else {
            for (Order o : allOrdersList) {
                if (selectedStatusFilter.equalsIgnoreCase(o.getStatus()) ||
                    ("Chờ xác nhận".equalsIgnoreCase(selectedStatusFilter) && "Đang xử lý".equalsIgnoreCase(o.getStatus()))) {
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

        // Hide "Tồn kho theo Size / Màu" card on 3 specific tabs: "Chờ xác nhận", "Đang giao", "Yêu cầu trả hàng"
        if (binding != null && binding.cardStockSummary != null) {
            if ("Chờ xác nhận".equalsIgnoreCase(selectedStatusFilter) ||
                "Đang giao".equalsIgnoreCase(selectedStatusFilter) ||
                "Yêu cầu trả hàng".equalsIgnoreCase(selectedStatusFilter)) {
                binding.cardStockSummary.setVisibility(View.GONE);
            } else {
                binding.cardStockSummary.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    public void onConfirmOrder(Order order) {
        if (getContext() == null || order == null) return;

        String currentSt = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";
        String nextStatus = "Đang giao";
        String message = "Cửa hàng đã xác nhận, đang đóng gói";
        String defaultDesc = "Nhân viên xác nhận và đóng gói đơn hàng";

        if ("Đang giao".equalsIgnoreCase(currentSt)) {
            nextStatus = "Đã hoàn thành";
            message = "Giao hàng thành công";
            defaultDesc = "Đơn hàng đã được giao thành công";
        } else if ("Yêu cầu trả hàng".equalsIgnoreCase(currentSt)) {
            nextStatus = "Đã hoàn trả";
            message = "Đã chấp nhận trả hàng";
            defaultDesc = "Cửa hàng đã chấp nhận yêu cầu trả hàng";
        }

        final String targetStatus = nextStatus;
        final String trackingMsg = message;
        final String defaultDescFinal = defaultDesc;

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_return, null);
        EditText etNote = dialogView.findViewById(R.id.etReason);
        if (etNote != null) {
            etNote.setHint("Nhập ghi chú vận chuyển (VD: Shipper đang giao...)...");
        }

        new AlertDialog.Builder(getContext())
                .setTitle("Cập nhật đơn hàng #DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId()))
                .setMessage("Chuyển trạng thái sang: " + targetStatus)
                .setView(dialogView)
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    String noteInput = etNote != null ? etNote.getText().toString().trim() : "";
                    order.setStatus(targetStatus);
                    if (!noteInput.isEmpty()) {
                        order.setNote(noteInput);
                    }
                    orderRepository.updateOrderStatus(order, trackingMsg, noteInput.isEmpty() ? defaultDescFinal : noteInput);
                    Toast.makeText(getContext(), "Đã cập nhật đơn hàng #" + order.getId() + " sang " + targetStatus, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onRejectOrder(Order order) {
        if (getContext() == null || order == null) return;

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_return, null);
        EditText etNote = dialogView.findViewById(R.id.etReason);
        if (etNote != null) {
            etNote.setHint("Nhập lý do từ chối đơn hàng...");
        }

        new AlertDialog.Builder(getContext())
                .setTitle("Từ chối đơn hàng #DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId()))
                .setView(dialogView)
                .setPositiveButton("Từ chối đơn", (dialog, which) -> {
                    String reason = etNote != null ? etNote.getText().toString().trim() : "Cửa hàng từ chối đơn hàng";
                    order.setStatus("Đã từ chối");
                    order.setCancelReason(reason);
                    order.setCancelTime(System.currentTimeMillis());
                    orderRepository.updateOrderStatus(order, "Đơn hàng đã bị từ chối", "Lý do: " + reason);
                    Toast.makeText(getContext(), "Đã từ chối đơn hàng #" + order.getId(), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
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
