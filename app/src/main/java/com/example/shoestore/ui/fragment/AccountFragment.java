package com.example.shoestore.ui.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.shoestore.R;
import com.example.shoestore.databinding.FragmentAccountBinding;
import com.example.shoestore.model.User;
import com.example.shoestore.repository.UserRepository;
import com.example.shoestore.repository.NotificationRepository;
import com.example.shoestore.ui.activity.LoginActivity;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class AccountFragment extends Fragment {
    private FragmentAccountBinding binding;
    private UserRepository userRepository;
    private NotificationRepository notificationRepository;
    private User currentUser;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentAccountBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        userRepository = new UserRepository(requireActivity().getApplication());
        notificationRepository = new NotificationRepository(requireActivity().getApplication());
        SharedPrefManager pref = SharedPrefManager.getInstance(requireContext());
        int userId = pref.getUserId();
        String role = pref.getUserRole();

        // 1. Immediately render header from SharedPrefManager (eliminates placeholder text)
        String prefName = pref.getUserName();
        String prefEmail = pref.getUserEmail();
        String prefPhone = pref.getUserPhone();
        updateUserInfo(prefName, prefEmail, prefPhone);

        // 2. Observe Unread Notifications Count
        if (userId > 0) {
            notificationRepository.getUnreadCountForUser(String.valueOf(userId), role).observe(getViewLifecycleOwner(), unreadCount -> {
                if (binding != null && binding.tvNotificationBadge != null) {
                    if (unreadCount != null && unreadCount > 0) {
                        binding.tvNotificationBadge.setVisibility(View.VISIBLE);
                        if (unreadCount > 99) {
                            binding.tvNotificationBadge.setText("99+");
                        } else {
                            binding.tvNotificationBadge.setText(String.valueOf(unreadCount));
                        }
                    } else {
                        binding.tvNotificationBadge.setVisibility(View.GONE);
                    }
                }
            });
        }

        // 3. Observe Room DB
        userRepository.getUserById(userId).observe(getViewLifecycleOwner(), user -> {
            if (user != null && isAdded() && binding != null) {
                currentUser = user;
                updateUserInfo(user.getFullName(), user.getEmail(), user.getPhoneNumber());
            }
        });

        // 3. Listen to Firebase Realtime Database
        userRepository.listenUserFromFirebase(userId, new UserRepository.OnUserResultCallback() {
            @Override
            public void onResult(User user) {
                if (user != null && isAdded() && binding != null) {
                    currentUser = user;
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (isAdded() && binding != null) {
                                updateUserInfo(user.getFullName(), user.getEmail(), user.getPhoneNumber());
                            }
                        });
                    }
                }
            }

            @Override
            public void onError(String message) {}
        });

        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser != null) {
            String uid = fUser.getUid();
            String email = fUser.getEmail() != null ? fUser.getEmail() : "";
            FirebaseFirestore.getInstance().collection("users").document(uid).get().addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists() && isAdded() && binding != null) {
                    String name = documentSnapshot.getString("fullName");
                    String phone = documentSnapshot.getString("phone");
                    updateUserInfo(name, email, phone);
                }
            });
        }

        setupMenuClickListeners(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getContext() != null) {
            SharedPrefManager pref = SharedPrefManager.getInstance(requireContext());
            updateUserInfo(pref.getUserName(), pref.getUserEmail(), pref.getUserPhone());
        }
    }

    private void updateUserInfo(String name, String email, String phone) {
        if (binding == null) return;
        if (name != null && !name.trim().isEmpty()) {
            binding.tvUserName.setText(name);
            binding.tvAvatar.setText(name.trim().substring(0, 1).toUpperCase(Locale.ROOT));
        } else {
            binding.tvUserName.setText("Khách hàng");
            binding.tvAvatar.setText("K");
        }

        String emailStr = email != null ? email : "";
        String phoneStr = phone != null ? phone : "";
        String contactInfo;
        if (!emailStr.isEmpty() && !phoneStr.isEmpty()) {
            contactInfo = emailStr + " · " + phoneStr;
        } else if (!emailStr.isEmpty()) {
            contactInfo = emailStr;
        } else if (!phoneStr.isEmpty()) {
            contactInfo = phoneStr;
        } else {
            contactInfo = "Chưa cập nhật liên hệ";
        }
        binding.tvUserContact.setText(contactInfo);
    }

    private void setupMenuClickListeners(View rootView) {
        binding.menuProfileInfo.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.ProfileInfoActivity.class);
            startActivity(intent);
        });

        binding.menuChangePassword.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.ChangePasswordActivity.class);
            startActivity(intent);
        });

        binding.menuAddressBook.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.AddressListActivity.class);
            startActivity(intent);
        });

        binding.menuDiscounts.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.CustomerDiscountsActivity.class);
            startActivity(intent);
        });

        binding.menuNotifications.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.NotificationActivity.class);
            startActivity(intent);
        });

        binding.menuReturns.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.CustomerReturnsActivity.class);
            startActivity(intent);
        });

        binding.menuReviews.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.CustomerReviewsActivity.class);
            startActivity(intent);
        });

        binding.menuSupportChat.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.ChatActivity.class);
            startActivity(intent);
        });

        binding.btnLogout.setOnClickListener(v -> {
            int userId = SharedPrefManager.getInstance(requireContext()).getUserId();

            try {
                FirebaseAuth.getInstance().signOut();
            } catch (Exception ignored) {}

            Context appContext = requireContext().getApplicationContext();
            SharedPrefManager.getInstance(appContext).logout();
            com.example.shoestore.utils.GuestDataManager.getInstance(appContext).clearAllGuestData();

            com.example.shoestore.database.AppDatabase.databaseWriteExecutor.execute(() -> {
                com.example.shoestore.database.AppDatabase db = com.example.shoestore.database.AppDatabase.getDatabase(appContext);
                if (userId > 0) {
                    db.cartItemDao().clearCart(userId);
                }
            });

            Toast.makeText(requireContext(), "Đã đăng xuất!", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(requireContext(), com.example.shoestore.ui.activity.CustomerMainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
