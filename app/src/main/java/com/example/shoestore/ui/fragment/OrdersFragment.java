package com.example.shoestore.ui.fragment;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.shoestore.R;
import com.example.shoestore.databinding.FragmentOrdersBinding;
import com.example.shoestore.model.CartItem;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderDisplayItem;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.model.Review;
import com.example.shoestore.model.TrackingItem;
import com.example.shoestore.repository.CartRepository;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.ReviewRepository;
import com.example.shoestore.ui.activity.CustomerMainActivity;
import com.example.shoestore.ui.activity.LoginActivity;
import com.example.shoestore.ui.activity.OrderDetailActivity;
import com.example.shoestore.ui.activity.OrderTrackingActivity;
import com.example.shoestore.ui.adapter.OrderAdapter;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class OrdersFragment extends Fragment implements OrderAdapter.OnOrderActionListener {
    private static final String TAG = "OrdersFragment";
    private FragmentOrdersBinding binding;
    private OrderRepository orderRepository;
    private CartRepository cartRepository;
    private ReviewRepository reviewRepository;
    private OrderAdapter adapter;

    private int userId;
    private String selectedStatusFilter = "Tất cả";
    private String searchQuery = "";

    private DatabaseReference rootRef;
    private ValueEventListener firebaseListener;
    private final List<OrderDisplayItem> allUserOrders = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getActivity() == null) return;

        orderRepository = new OrderRepository(getActivity().getApplication());
        cartRepository = new CartRepository(getActivity().getApplication());
        reviewRepository = new ReviewRepository(getActivity().getApplication());
        userId = SharedPrefManager.getInstance(getContext()).getUserId();

        adapter = new OrderAdapter(this);
        binding.rvOrders.setAdapter(adapter);

        setupSearchBar();
        setupFilterChips();

        binding.swipeRefresh.setOnRefreshListener(this::loadUserOrdersFromFirebase);
        binding.btnShopNow.setOnClickListener(v -> navigateToHomeTab());

        loadUserOrdersFromFirebase();
    }

    @Override
    public void onStart() {
        super.onStart();
        setupFirebaseRealtimeListener();
    }

    @Override
    public void onStop() {
        super.onStop();
        removeFirebaseRealtimeListener();
    }

    private void setupSearchBar() {
        binding.etSearchOrder.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                if (!searchQuery.isEmpty()) {
                    binding.ivClearSearch.setVisibility(View.VISIBLE);
                } else {
                    binding.ivClearSearch.setVisibility(View.GONE);
                }
                applyFilterAndSearch();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.ivClearSearch.setOnClickListener(v -> {
            binding.etSearchOrder.setText("");
            searchQuery = "";
            applyFilterAndSearch();
        });
    }

    private void setupFilterChips() {
        binding.chipAll.setOnClickListener(v -> selectChip("Tất cả", binding.chipAll));
        binding.chipPending.setOnClickListener(v -> selectChip("Chờ xác nhận", binding.chipPending));
        binding.chipShipping.setOnClickListener(v -> selectChip("Đang giao", binding.chipShipping));
        binding.chipCompleted.setOnClickListener(v -> selectChip("Đã hoàn thành", binding.chipCompleted));
        binding.chipCancelled.setOnClickListener(v -> selectChip("Đã hủy", binding.chipCancelled));
        binding.chipReturned.setOnClickListener(v -> selectChip("Trả hàng", binding.chipReturned));
    }

    private void selectChip(String status, TextView selectedChip) {
        selectedStatusFilter = status;

        TextView[] chips = new TextView[]{
                binding.chipAll, binding.chipPending, binding.chipShipping, binding.chipCompleted, binding.chipCancelled, binding.chipReturned
        };

        for (TextView chip : chips) {
            chip.setBackgroundResource(R.drawable.bg_chip_white_unselected);
            chip.setTextColor(Color.parseColor("#333333"));
            chip.setTypeface(null, android.graphics.Typeface.BOLD);
        }

        selectedChip.setBackgroundResource(R.drawable.bg_chip_black_selected);
        selectedChip.setTextColor(Color.parseColor("#FFFFFF"));
        selectedChip.setTypeface(null, android.graphics.Typeface.BOLD);

        applyFilterAndSearch();
    }

    private void setupFirebaseRealtimeListener() {
        if (userId <= 0) return;
        removeFirebaseRealtimeListener();

        rootRef = FirebaseDatabase.getInstance().getReference();
        firebaseListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (getActivity() == null) return;
                parseFirebaseSnapshot(snapshot);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Firebase orders listener cancelled: " + error.getMessage());
                if (binding != null) binding.swipeRefresh.setRefreshing(false);
            }
        };

        rootRef.addValueEventListener(firebaseListener);
    }

    private void removeFirebaseRealtimeListener() {
        if (rootRef != null && firebaseListener != null) {
            rootRef.removeEventListener(firebaseListener);
            firebaseListener = null;
        }
    }

    private void loadUserOrdersFromFirebase() {
        if (binding != null) binding.swipeRefresh.setRefreshing(true);
        if (userId <= 0) {
            if (binding != null) binding.swipeRefresh.setRefreshing(false);
            return;
        }

        FirebaseDatabase.getInstance().getReference().addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (getActivity() == null) return;
                parseFirebaseSnapshot(snapshot);
                if (binding != null) binding.swipeRefresh.setRefreshing(false);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (binding != null) binding.swipeRefresh.setRefreshing(false);
            }
        });
    }

    private void parseFirebaseSnapshot(DataSnapshot snapshot) {
        allUserOrders.clear();
        DataSnapshot ordersSnap = snapshot.child("orders");
        DataSnapshot detailsSnap = snapshot.child("order_details");

        if (!ordersSnap.exists()) {
            updateChipCounts();
            applyFilterAndSearch();
            return;
        }

        for (DataSnapshot child : ordersSnap.getChildren()) {
            try {
                Order order = child.getValue(Order.class);
                if (order != null && order.getUserId() == userId) {
                    if (order.getId() <= 0 && child.getKey() != null) {
                        try {
                            order.setId(Integer.parseInt(child.getKey()));
                        } catch (Exception ignored) {}
                    }

                    // Parse Order Details for this order
                    String orderIdStr = String.valueOf(order.getId());
                    List<OrderDetail> detailList = new ArrayList<>();
                    if (detailsSnap.hasChild(orderIdStr)) {
                        for (DataSnapshot dChild : detailsSnap.child(orderIdStr).getChildren()) {
                            try {
                                OrderDetail detail = dChild.getValue(OrderDetail.class);
                                if (detail != null) {
                                    detailList.add(detail);
                                }
                            } catch (Exception ignored) {}
                        }
                    }

                    // Parse Tracking Item for latest update
                    TrackingItem latestTracking = null;
                    if (child.hasChild("trackingHistory")) {
                        long maxTime = 0;
                        for (DataSnapshot tChild : child.child("trackingHistory").getChildren()) {
                            try {
                                TrackingItem ti = tChild.getValue(TrackingItem.class);
                                if (ti != null && ti.getTime() > maxTime) {
                                    maxTime = ti.getTime();
                                    latestTracking = ti;
                                }
                            } catch (Exception ignored) {}
                        }
                    }

                    allUserOrders.add(new OrderDisplayItem(order, detailList, latestTracking));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error parsing order: " + e.getMessage());
            }
        }

        // Sort descending by orderDate (newest first)
        Collections.sort(allUserOrders, (o1, o2) -> Long.compare(o2.getOrder().getOrderDate(), o1.getOrder().getOrderDate()));

        updateChipCounts();
        applyFilterAndSearch();
    }

    private boolean isReturnStatus(String st) {
        if (st == null) return false;
        String s = st.trim();
        return "Đã hoàn tiền".equalsIgnoreCase(s)
                || "Đã hoàn trả".equalsIgnoreCase(s)
                || "Yêu cầu trả hàng".equalsIgnoreCase(s)
                || "Chờ duyệt".equalsIgnoreCase(s)
                || "Đã chấp nhận".equalsIgnoreCase(s)
                || "Đã chấp nhận trả".equalsIgnoreCase(s)
                || "Đã nhận hàng trả".equalsIgnoreCase(s)
                || "Đã nhận hàng".equalsIgnoreCase(s);
    }

    private void updateChipCounts() {
        int countAll = allUserOrders.size();
        int countPending = 0;
        int countShipping = 0;
        int countCompleted = 0;
        int countCancelled = 0;
        int countReturned = 0;

        for (OrderDisplayItem item : allUserOrders) {
            Order o = item.getOrder();
            if (o == null) continue;
            String st = o.getStatus() != null ? o.getStatus() : "Chờ xác nhận";

            if ("Chờ xác nhận".equalsIgnoreCase(st) || "Đang xử lý".equalsIgnoreCase(st)) {
                countPending++;
            } else if ("Đang giao".equalsIgnoreCase(st)) {
                countShipping++;
            } else if ("Đã hoàn thành".equalsIgnoreCase(st) || "Hoàn thành".equalsIgnoreCase(st)) {
                countCompleted++;
            } else if ("Đã hủy".equalsIgnoreCase(st) || "Từ chối".equalsIgnoreCase(st)) {
                countCancelled++;
            } else if (isReturnStatus(st)) {
                countReturned++;
            }
        }

        binding.chipAll.setText("Tất cả " + countAll);
        binding.chipPending.setText("Chờ xác nhận " + countPending);
        binding.chipShipping.setText("Đang giao " + countShipping);
        binding.chipCompleted.setText("Đã hoàn thành " + countCompleted);
        binding.chipCancelled.setText("Đã hủy " + countCancelled);
        binding.chipReturned.setText("Trả hàng " + countReturned);
    }

    private void applyFilterAndSearch() {
        List<OrderDisplayItem> filteredList = new ArrayList<>();

        for (OrderDisplayItem item : allUserOrders) {
            Order o = item.getOrder();
            if (o == null) continue;

            String st = o.getStatus() != null ? o.getStatus() : "Chờ xác nhận";

            // 1. Status Filter match
            boolean matchesStatus = false;
            if ("Tất cả".equals(selectedStatusFilter)) {
                matchesStatus = true;
            } else if ("Chờ xác nhận".equals(selectedStatusFilter)) {
                matchesStatus = "Chờ xác nhận".equalsIgnoreCase(st) || "Đang xử lý".equalsIgnoreCase(st);
            } else if ("Đang giao".equals(selectedStatusFilter)) {
                matchesStatus = "Đang giao".equalsIgnoreCase(st);
            } else if ("Đã hoàn thành".equals(selectedStatusFilter)) {
                matchesStatus = "Đã hoàn thành".equalsIgnoreCase(st) || "Hoàn thành".equalsIgnoreCase(st);
            } else if ("Đã hủy".equals(selectedStatusFilter)) {
                matchesStatus = "Đã hủy".equalsIgnoreCase(st) || "Từ chối".equalsIgnoreCase(st);
            } else if ("Trả hàng".equals(selectedStatusFilter)) {
                matchesStatus = isReturnStatus(st);
            }

            // 2. Search Query match (order code or product names)
            boolean matchesSearch = false;
            if (searchQuery.isEmpty()) {
                matchesSearch = true;
            } else {
                String codeStr = "dh" + String.format(Locale.getDefault(), "%04d", o.getId());
                String rawIdStr = String.valueOf(o.getId());
                if (codeStr.contains(searchQuery) || rawIdStr.contains(searchQuery)) {
                    matchesSearch = true;
                } else {
                    // Check product names inside order details
                    for (OrderDetail d : item.getDetails()) {
                        if (d.getProductName() != null && d.getProductName().toLowerCase(Locale.ROOT).contains(searchQuery)) {
                            matchesSearch = true;
                            break;
                        }
                    }
                }
            }

            if (matchesStatus && matchesSearch) {
                filteredList.add(item);
            }
        }

        adapter.setItems(filteredList);

        if (filteredList.isEmpty()) {
            binding.rvOrders.setVisibility(View.GONE);
            binding.layoutEmptyView.setVisibility(View.VISIBLE);

            if (!searchQuery.isEmpty()) {
                binding.tvEmptyTitle.setText("Không tìm thấy đơn phù hợp");
                binding.tvEmptySubtitle.setText("Thử tìm kiếm bằng từ khóa hoặc mã đơn khác nhé.");
            } else {
                binding.tvEmptyTitle.setText("Chưa có đơn hàng nào");
                binding.tvEmptySubtitle.setText("Hãy chọn những đôi giày yêu thích và đặt hàng ngay nhé!");
            }
        } else {
            binding.rvOrders.setVisibility(View.VISIBLE);
            binding.layoutEmptyView.setVisibility(View.GONE);
        }
    }

    @Override
    public void onOrderDetailClick(Order order) {
        if (order == null) return;
        Intent intent = new Intent(getContext(), OrderDetailActivity.class);
        intent.putExtra("ORDER_ID", order.getId());
        startActivity(intent);
    }

    @Override
    public void onCancelOrderClick(Order order) {
        if (getContext() == null || order == null) return;

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_return, null);
        EditText etReason = dialogView.findViewById(R.id.etReason);
        if (etReason != null) {
            etReason.setHint("Nhập lý do hủy đơn hàng (tùy chọn)...");
        }

        new AlertDialog.Builder(getContext())
                .setTitle("Hủy đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", order.getId()))
                .setMessage("Bạn có chắc chắn muốn hủy đơn hàng này không?")
                .setView(dialogView)
                .setPositiveButton("Hủy đơn", (dialog, which) -> {
                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                    if (reason.isEmpty()) reason = "Người dùng đổi ý không muốn mua nữa";

                    order.setStatus("Đã hủy");
                    order.setCancelReason(reason);
                    order.setCancelTime(System.currentTimeMillis());

                    orderRepository.cancelOrder(order, () -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                Toast.makeText(getContext(), "Đã hủy đơn hàng thành công", Toast.LENGTH_SHORT).show();
                                loadUserOrdersFromFirebase();
                            });
                        }
                    });
                })
                .setNegativeButton("Quay lại", null)
                .show();
    }

    @Override
    public void onTrackOrderClick(Order order) {
        if (order == null) return;
        Intent intent = new Intent(getContext(), OrderTrackingActivity.class);
        intent.putExtra("ORDER_ID", order.getId());
        startActivity(intent);
    }

    @Override
    public void onReviewOrderClick(Order order) {
        if (getContext() == null || order == null) return;

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_review, null);
        RatingBar ratingBar = dialogView.findViewById(R.id.ratingBar);
        EditText etComment = dialogView.findViewById(R.id.etComment);

        new AlertDialog.Builder(getContext())
                .setTitle("Đánh giá đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", order.getId()))
                .setView(dialogView)
                .setPositiveButton("Gửi đánh giá", (dialog, which) -> {
                    float rating = ratingBar != null ? ratingBar.getRating() : 5.0f;
                    String comment = etComment != null ? etComment.getText().toString().trim() : "";

                    order.setReviewed(true);
                    order.setReviewedAt(System.currentTimeMillis());
                    order.setRating(rating);
                    order.setReviewComment(comment);
                    orderRepository.updateOrder(order);

                    Review review = new Review(
                            0,
                            "Đơn hàng #DH" + String.format(Locale.getDefault(), "%04d", order.getId()),
                            order.getUserId(),
                            SharedPrefManager.getInstance(getContext()).getUserName(),
                            rating,
                            comment,
                            "Đánh giá đơn hàng",
                            order.getReviewedAt(),
                            false,
                            order.getId()
                    );
                    reviewRepository.insertReview(review);

                    Toast.makeText(getContext(), "Cảm ơn bạn đã đánh giá!", Toast.LENGTH_SHORT).show();
                    loadUserOrdersFromFirebase();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onReorderClick(Order order, List<OrderDetail> details) {
        if (getContext() == null || details == null || details.isEmpty()) {
            Toast.makeText(getContext(), "Không tìm thấy sản phẩm để mua lại!", Toast.LENGTH_SHORT).show();
            return;
        }

        int count = 0;
        for (OrderDetail detail : details) {
            CartItem item = new CartItem(userId, detail.getProductId(), detail.getSize(), detail.getColor(), detail.getQuantity());
            cartRepository.addToCart(item, 999, null);
            count++;
        }

        Toast.makeText(getContext(), "Đã thêm " + count + " sản phẩm vào giỏ hàng!", Toast.LENGTH_SHORT).show();

        // Navigate to Cart Tab
        Intent intent = new Intent(getContext(), CustomerMainActivity.class);
        intent.putExtra(LoginActivity.EXTRA_TARGET_TAB, R.id.nav_cart);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    @Override
    public void onReturnOrderClick(Order order) {
        if (getContext() == null || order == null) return;
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_return, null);
        EditText etReason = dialogView.findViewById(R.id.etReason);

        new AlertDialog.Builder(getContext())
                .setTitle("Yêu cầu trả hàng / hoàn tiền")
                .setMessage("Vui lòng nhập lý do muốn trả sản phẩm:")
                .setView(dialogView)
                .setPositiveButton("Gửi yêu cầu", (dialog, which) -> {
                    String reason = etReason != null ? etReason.getText().toString().trim() : "";
                    String noteText = "Trả hàng: " + (reason.isEmpty() ? "Đã hoàn tiền" : reason);
                    orderRepository.requestReturnOrder(order, noteText, () -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                Toast.makeText(getContext(), "Đã gửi yêu cầu trả hàng thành công", Toast.LENGTH_SHORT).show();
                                loadUserOrdersFromFirebase();
                            });
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void navigateToHomeTab() {
        if (getActivity() instanceof CustomerMainActivity) {
            BottomNavigationView bottomNav = getActivity().findViewById(R.id.bottom_navigation);
            if (bottomNav != null) {
                bottomNav.setSelectedItemId(R.id.nav_home);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        removeFirebaseRealtimeListener();
        binding = null;
    }
}
