package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.ChatMessage;
import com.example.shoestore.model.NotificationItem;
import com.example.shoestore.repository.NotificationRepository;
import com.example.shoestore.ui.adapter.ChatAdapter;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChatActivity extends AppCompatActivity implements ChatAdapter.OnProductMessageClickListener {

    public static final String EXTRA_CUSTOMER_ID = "EXTRA_CUSTOMER_ID";
    public static final String EXTRA_CUSTOMER_NAME = "EXTRA_CUSTOMER_NAME";
    public static final String EXTRA_IS_STAFF = "EXTRA_IS_STAFF";

    public static final String EXTRA_PRODUCT_ID = "EXTRA_PRODUCT_ID";
    public static final String EXTRA_PRODUCT_NAME = "EXTRA_PRODUCT_NAME";
    public static final String EXTRA_PRODUCT_IMAGE = "EXTRA_PRODUCT_IMAGE";
    public static final String EXTRA_PRODUCT_PRICE = "EXTRA_PRODUCT_PRICE";

    private static final String TAG = "ChatActivity";

    private ImageView btnBack;
    private TextView tvChatTitle;
    private TextView tvChatSubtitle;
    private TextView btnToggleClose;
    private RecyclerView rvMessages;
    private View layoutEmptyChat;
    private ProgressBar pbChatLoading;

    private TextView chipSuggestSize;
    private TextView chipSuggestStock;
    private TextView chipSuggestOrder;
    private TextView chipSuggestReturn;
    private TextView chipSuggest5;
    private TextView chipSuggest6;

    private ImageView btnAttachImage;
    private EditText etMessageInput;
    private View btnSendMessage;

    private ChatAdapter adapter;
    private DatabaseReference chatRef;
    private DatabaseReference messagesRef;
    private ValueEventListener messagesListener;
    private ValueEventListener statusListener;

    private boolean isStaff = false;
    private String currentRole = "customer";
    private String customerId = "";
    private String customerName = "Khách hàng";
    private int myUserId = -1;
    private String myUserName = "";

    private ActivityResultLauncher<Intent> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
            Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_chat);

        initViews();
        setupUserData();
        setupGalleryLauncher();
        setupRecyclerViewAndListeners();
        checkAndSendProductCard(savedInstanceState);
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvChatTitle = findViewById(R.id.tvChatTitle);
        tvChatSubtitle = findViewById(R.id.tvChatSubtitle);
        btnToggleClose = findViewById(R.id.btnToggleClose);
        rvMessages = findViewById(R.id.rvMessages);
        layoutEmptyChat = findViewById(R.id.layoutEmptyChat);
        pbChatLoading = findViewById(R.id.pbChatLoading);

        chipSuggestSize = findViewById(R.id.chipSuggestSize);
        chipSuggestStock = findViewById(R.id.chipSuggestStock);
        chipSuggestOrder = findViewById(R.id.chipSuggestOrder);
        chipSuggestReturn = findViewById(R.id.chipSuggestReturn);
        chipSuggest5 = findViewById(R.id.chipSuggest5);
        chipSuggest6 = findViewById(R.id.chipSuggest6);

        btnAttachImage = findViewById(R.id.btnAttachImage);
        etMessageInput = findViewById(R.id.etMessageInput);
        btnSendMessage = findViewById(R.id.btnSendMessage);
    }

    private void setupUserData() {
        SharedPrefManager pref = SharedPrefManager.getInstance(this);
        myUserId = pref.getUserId();
        myUserName = pref.getUserName() != null ? pref.getUserName() : "Người dùng";
        String userRole = pref.getUserRole() != null ? pref.getUserRole().toUpperCase() : "CUSTOMER";

        isStaff = getIntent().getBooleanExtra(EXTRA_IS_STAFF, false) || "STAFF".equals(userRole) || "ADMIN".equals(userRole);
        currentRole = isStaff ? "staff" : "customer";

        if (isStaff) {
            customerId = getIntent().getStringExtra(EXTRA_CUSTOMER_ID);
            customerName = getIntent().getStringExtra(EXTRA_CUSTOMER_NAME);
            if (customerId == null || customerId.isEmpty()) customerId = "1";
            if (customerName == null || customerName.isEmpty()) customerName = "Khách hàng #" + customerId;

            if (tvChatTitle != null) tvChatTitle.setText(customerName);
            if (tvChatSubtitle != null) tvChatSubtitle.setText("Hỗ trợ trực tiếp");
            if (btnToggleClose != null) btnToggleClose.setVisibility(View.VISIBLE);
        } else {
            customerId = String.valueOf(myUserId);
            customerName = myUserName;

            if (tvChatTitle != null) tvChatTitle.setText("Hỗ trợ ShoeStore");
            if (tvChatSubtitle != null) tvChatSubtitle.setText("Phản hồi trong ít phút");
            if (btnToggleClose != null) btnToggleClose.setVisibility(View.GONE);
        }

        chatRef = FirebaseDatabase.getInstance().getReference("chats").child(customerId);
        messagesRef = chatRef.child("messages");
    }

    private void setupGalleryLauncher() {
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            processAndSendImage(imageUri);
                        }
                    }
                }
        );
    }

    private void setupRecyclerViewAndListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        adapter = new ChatAdapter(currentRole, this);
        if (rvMessages != null) {
            LinearLayoutManager layoutManager = new LinearLayoutManager(this);
            layoutManager.setStackFromEnd(true);
            rvMessages.setLayoutManager(layoutManager);
            rvMessages.setAdapter(adapter);
        }

        if (btnSendMessage != null) {
            btnSendMessage.setOnClickListener(v -> sendTextMessage());
        }

        if (btnAttachImage != null) {
            btnAttachImage.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setType("image/*");
                galleryLauncher.launch(intent);
            });
        }

        // Setup Suggestion Chips for Staff vs Customer
        if (isStaff) {
            if (chipSuggestSize != null) chipSuggestSize.setText("Chào bạn, ShoeStore có thể giúp gì cho bạn ạ?");
            if (chipSuggestStock != null) chipSuggestStock.setText("Bạn cho shop xin size chân hoặc chiều dài bàn chân để tư vấn nhé");
            if (chipSuggestOrder != null) chipSuggestOrder.setText("Sản phẩm này hiện còn hàng ạ");
            if (chipSuggestReturn != null) chipSuggestReturn.setText("Bạn cho shop xin mã đơn hàng để kiểm tra nhé");
            if (chipSuggest5 != null) {
                chipSuggest5.setVisibility(View.VISIBLE);
                chipSuggest5.setText("Shop hỗ trợ đổi trả trong 7 ngày nếu sản phẩm còn nguyên tem mác ạ");
            }
            if (chipSuggest6 != null) {
                chipSuggest6.setVisibility(View.VISIBLE);
                chipSuggest6.setText("Cảm ơn bạn đã quan tâm ShoeStore!");
            }
        } else {
            if (chipSuggestSize != null) chipSuggestSize.setText("Tư vấn size");
            if (chipSuggestStock != null) chipSuggestStock.setText("Còn hàng không?");
            if (chipSuggestOrder != null) chipSuggestOrder.setText("Hỏi về đơn hàng");
            if (chipSuggestReturn != null) chipSuggestReturn.setText("Đổi trả hàng");
            if (chipSuggest5 != null) chipSuggest5.setVisibility(View.GONE);
            if (chipSuggest6 != null) chipSuggest6.setVisibility(View.GONE);
        }

        setupChip(chipSuggestSize);
        setupChip(chipSuggestStock);
        setupChip(chipSuggestOrder);
        setupChip(chipSuggestReturn);
        setupChip(chipSuggest5);
        setupChip(chipSuggest6);

        // Toggle Close Conversation (Staff only)
        if (btnToggleClose != null) {
            btnToggleClose.setOnClickListener(v -> {
                chatRef.child("status").addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String currentStatus = snapshot.getValue(String.class);
                        boolean isClosed = "closed".equalsIgnoreCase(currentStatus);

                        if (isClosed) {
                            // Reopen
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "open");
                            chatRef.updateChildren(updates).addOnSuccessListener(aVoid ->
                                Toast.makeText(ChatActivity.this, "Đã mở lại cuộc trò chuyện", Toast.LENGTH_SHORT).show()
                            ).addOnFailureListener(e ->
                                Toast.makeText(ChatActivity.this, "Lỗi mở lại cuộc trò chuyện: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                            );
                        } else {
                            // Prompt confirmation to close conversation
                            new com.google.android.material.dialog.MaterialAlertDialogBuilder(ChatActivity.this)
                                    .setTitle("Đóng hội thoại")
                                    .setMessage("Bạn có chắc muốn đóng hội thoại hỗ trợ với " + customerName + "?")
                                    .setPositiveButton("Đóng", (dialog, which) -> performCloseConversation())
                                    .setNegativeButton("Hủy", null)
                                    .show();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
            });
        }

        listenConversationStatus();
        listenRealtimeMessages();
    }

    private void performCloseConversation() {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "closed");
        updates.put("unreadForStaff", 0);

        chatRef.updateChildren(updates).addOnSuccessListener(aVoid -> {
            String sysKey = messagesRef.push().getKey();
            if (sysKey != null) {
                ChatMessage sysMsg = new ChatMessage();
                sysMsg.setId(sysKey);
                sysMsg.setSenderId("system");
                sysMsg.setSenderRole("system");
                sysMsg.setSenderName("Hệ thống");
                sysMsg.setType("system");
                sysMsg.setContent("Cuộc hội thoại đã được nhân viên " + myUserName + " đóng");
                sysMsg.setTimestamp(System.currentTimeMillis());
                sysMsg.setRead(true);

                messagesRef.child(sysKey).setValue(sysMsg);
            }
            Toast.makeText(ChatActivity.this, "Đã đóng cuộc trò chuyện", Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Lỗi đóng hội thoại: " + e.getMessage(), e);
            Toast.makeText(ChatActivity.this, "Không thể đóng hội thoại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void listenConversationStatus() {
        statusListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String status = snapshot.getValue(String.class);
                boolean isClosed = "closed".equalsIgnoreCase(status);
                updateConversationStateUI(isClosed);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        chatRef.child("status").addValueEventListener(statusListener);
    }

    private void updateConversationStateUI(boolean isClosed) {
        if (isClosed) {
            if (isStaff && btnToggleClose != null) {
                btnToggleClose.setVisibility(View.VISIBLE);
                btnToggleClose.setText("Mở lại");
            }
            if (etMessageInput != null) {
                etMessageInput.setEnabled(false);
                etMessageInput.setHint("Hội thoại đã đóng");
            }
            if (btnSendMessage != null) {
                btnSendMessage.setEnabled(false);
                btnSendMessage.setAlpha(0.5f);
            }
            if (btnAttachImage != null) {
                btnAttachImage.setEnabled(false);
                btnAttachImage.setAlpha(0.5f);
            }
            View scrollSuggestions = findViewById(R.id.scrollSuggestions);
            if (scrollSuggestions != null) {
                scrollSuggestions.setVisibility(View.GONE);
            }
        } else {
            if (isStaff && btnToggleClose != null) {
                btnToggleClose.setVisibility(View.VISIBLE);
                btnToggleClose.setText("Đóng hội thoại");
            }
            if (etMessageInput != null) {
                etMessageInput.setEnabled(true);
                etMessageInput.setHint("Nhập tin nhắn...");
            }
            if (btnSendMessage != null) {
                btnSendMessage.setEnabled(true);
                btnSendMessage.setAlpha(1.0f);
            }
            if (btnAttachImage != null) {
                btnAttachImage.setEnabled(true);
                btnAttachImage.setAlpha(1.0f);
            }
            View scrollSuggestions = findViewById(R.id.scrollSuggestions);
            if (scrollSuggestions != null) {
                scrollSuggestions.setVisibility(View.VISIBLE);
            }
        }
    }

    private void setupChip(TextView chipView) {
        if (chipView != null) {
            chipView.setOnClickListener(v -> {
                CharSequence text = chipView.getText();
                if (text != null && etMessageInput != null && etMessageInput.isEnabled()) {
                    etMessageInput.setText(text);
                    etMessageInput.setSelection(text.length());
                }
            });
        }
    }

    private void listenRealtimeMessages() {
        if (pbChatLoading != null) pbChatLoading.setVisibility(View.VISIBLE);

        messagesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (pbChatLoading != null) pbChatLoading.setVisibility(View.GONE);

                List<ChatMessage> list = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            ChatMessage msg = child.getValue(ChatMessage.class);
                            if (msg != null) {
                                if (msg.getId() == null || msg.getId().isEmpty()) {
                                    msg.setId(child.getKey());
                                }

                                String msgRole = msg.getSenderRole() != null ? msg.getSenderRole().toLowerCase(Locale.ROOT) : "customer";
                                if (!msgRole.equalsIgnoreCase(currentRole) && !msg.isRead()) {
                                    child.getRef().child("read").setValue(true);
                                    msg.setRead(true);
                                }

                                list.add(msg);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing chat message: " + e.getMessage());
                        }
                    }
                }

                Collections.sort(list, (o1, o2) -> Long.compare(o1.getTimestamp(), o2.getTimestamp()));
                adapter.setMessages(list);

                if (list.isEmpty()) {
                    if (rvMessages != null) rvMessages.setVisibility(View.GONE);
                    if (layoutEmptyChat != null) layoutEmptyChat.setVisibility(View.VISIBLE);
                } else {
                    if (rvMessages != null) {
                        rvMessages.setVisibility(View.VISIBLE);
                        rvMessages.smoothScrollToPosition(list.size() - 1);
                    }
                    if (layoutEmptyChat != null) layoutEmptyChat.setVisibility(View.GONE);
                }

                // Reset unread counter for current user's side
                if (isStaff) {
                    chatRef.child("unreadForStaff").setValue(0);
                } else {
                    chatRef.child("unreadForCustomer").setValue(0);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (pbChatLoading != null) pbChatLoading.setVisibility(View.GONE);
                Toast.makeText(ChatActivity.this, "Lỗi kết nối Firebase: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        messagesRef.addValueEventListener(messagesListener);
    }

    private void checkAndSendProductCard(Bundle savedInstanceState) {
        if (savedInstanceState != null) return;

        int productId = getIntent().getIntExtra(EXTRA_PRODUCT_ID, -1);
        if (productId > 0) {
            String name = getIntent().getStringExtra(EXTRA_PRODUCT_NAME);
            String image = getIntent().getStringExtra(EXTRA_PRODUCT_IMAGE);
            double price = getIntent().getDoubleExtra(EXTRA_PRODUCT_PRICE, 0.0);

            String msgKey = messagesRef.push().getKey();
            ChatMessage productMsg = new ChatMessage();
            productMsg.setId(msgKey);
            productMsg.setSenderId(String.valueOf(myUserId));
            productMsg.setSenderRole(currentRole);
            productMsg.setSenderName(myUserName);
            productMsg.setType("product");
            productMsg.setProductId(productId);
            productMsg.setProductName(name != null ? name : "Sản phẩm");
            productMsg.setProductImage(image != null ? image : "");
            productMsg.setProductPrice(price);
            productMsg.setContent("Tôi muốn tư vấn về sản phẩm này");
            productMsg.setTimestamp(System.currentTimeMillis());
            productMsg.setRead(false);

            sendMessageToFirebase(productMsg);
        }
    }

    private void sendTextMessage() {
        if (etMessageInput == null) return;
        String text = etMessageInput.getText().toString().trim();
        if (text.isEmpty()) return;

        etMessageInput.setText("");

        String msgKey = messagesRef.push().getKey();
        ChatMessage msg = new ChatMessage();
        msg.setId(msgKey);
        msg.setSenderId(String.valueOf(myUserId));
        msg.setSenderRole(currentRole);
        msg.setSenderName(myUserName);
        msg.setType("text");
        msg.setContent(text);
        msg.setTimestamp(System.currentTimeMillis());
        msg.setRead(false);

        sendMessageToFirebase(msg);
    }

    private void processAndSendImage(Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            Bitmap original = BitmapFactory.decodeStream(is);
            if (is != null) is.close();

            if (original == null) {
                Toast.makeText(this, "Không thể đọc hình ảnh", Toast.LENGTH_SHORT).show();
                return;
            }

            int maxDim = 800;
            int width = original.getWidth();
            int height = original.getHeight();
            if (width > maxDim || height > maxDim) {
                float ratio = Math.min((float) maxDim / width, (float) maxDim / height);
                width = Math.round(ratio * width);
                height = Math.round(ratio * height);
                original = Bitmap.createScaledBitmap(original, width, height, true);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            original.compress(Bitmap.CompressFormat.JPEG, 75, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64Str = "data:image/jpeg;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP);

            String msgKey = messagesRef.push().getKey();
            ChatMessage imgMsg = new ChatMessage();
            imgMsg.setId(msgKey);
            imgMsg.setSenderId(String.valueOf(myUserId));
            imgMsg.setSenderRole(currentRole);
            imgMsg.setSenderName(myUserName);
            imgMsg.setType("image");
            imgMsg.setContent(base64Str);
            imgMsg.setTimestamp(System.currentTimeMillis());
            imgMsg.setRead(false);

            sendMessageToFirebase(imgMsg);

        } catch (Exception e) {
            Log.e(TAG, "Error encoding image to Base64: " + e.getMessage(), e);
            Toast.makeText(this, "Lỗi xử lý hình ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void sendMessageToFirebase(ChatMessage msg) {
        if (msg.getId() == null || msg.getId().isEmpty()) {
            msg.setId(messagesRef.push().getKey());
        }

        messagesRef.child(msg.getId()).setValue(msg).addOnSuccessListener(aVoid -> {
            String previewText = msg.getContent();
            if ("image".equals(msg.getType())) previewText = "[Hình ảnh]";
            else if ("product".equals(msg.getType())) previewText = "[Sản phẩm] " + msg.getProductName();

            Map<String, Object> updates = new HashMap<>();
            updates.put("customerId", customerId);
            updates.put("customerName", customerName);
            updates.put("lastMessage", previewText);
            updates.put("lastTime", msg.getTimestamp());
            updates.put("status", "open"); // Automatically reopens if closed

            chatRef.updateChildren(updates);

            String unreadKey = isStaff ? "unreadForCustomer" : "unreadForStaff";
            chatRef.child(unreadKey).runTransaction(new Transaction.Handler() {
                @NonNull
                @Override
                public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                    Integer val = currentData.getValue(Integer.class);
                    if (val == null) currentData.setValue(1);
                    else currentData.setValue(val + 1);
                    return Transaction.success(currentData);
                }

                @Override
                public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot currentData) {}
            });

            if (isStaff) {
                try {
                    NotificationRepository notificationRepository = new NotificationRepository(getApplication());
                    NotificationItem notif = new NotificationItem(
                            "notif_chat_" + System.currentTimeMillis(),
                            "Hỗ trợ ShoeStore",
                            myUserName + " đã phản hồi: " + previewText,
                            0,
                            "CUSTOMER",
                            customerId,
                            System.currentTimeMillis(),
                            false,
                            "CHAT_REPLY"
                    );
                    notificationRepository.sendNotification(notif);
                } catch (Exception e) {
                    Log.e(TAG, "Error sending chat reply notification: " + e.getMessage());
                }
            }
        }).addOnFailureListener(e ->
            Toast.makeText(ChatActivity.this, "Gửi tin nhắn thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show()
        );
    }

    @Override
    public void onProductMessageClick(int productId) {
        if (productId > 0) {
            Intent intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra("PRODUCT_ID", productId);
            startActivity(intent);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messagesRef != null && messagesListener != null) {
            messagesRef.removeEventListener(messagesListener);
        }
        if (chatRef != null && statusListener != null) {
            chatRef.child("status").removeEventListener(statusListener);
        }
    }
}
