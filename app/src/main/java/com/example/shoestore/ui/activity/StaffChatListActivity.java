package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Conversation;
import com.example.shoestore.ui.adapter.ConversationAdapter;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class StaffChatListActivity extends AppCompatActivity implements ConversationAdapter.OnConversationClickListener {

    private static final String TAG = "StaffChatListActivity";

    private ImageView btnBack;
    private EditText etSearchConversation;
    private RecyclerView rvConversations;
    private View layoutEmptyConversations;
    private ProgressBar pbConversationsLoading;

    private TextView chipFilterAll;
    private TextView chipFilterOpen;
    private TextView chipFilterClosed;

    private ConversationAdapter adapter;
    private DatabaseReference chatsRef;
    private ValueEventListener chatsListener;
    private List<Conversation> allConversations = new ArrayList<>();
    private String selectedStatusFilter = "ALL"; // "ALL" | "OPEN" | "CLOSED"

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_chat_list);

        initViews();
        setupRecyclerViewAndListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        etSearchConversation = findViewById(R.id.etSearchConversation);
        rvConversations = findViewById(R.id.rvConversations);
        layoutEmptyConversations = findViewById(R.id.layoutEmptyConversations);
        pbConversationsLoading = findViewById(R.id.pbConversationsLoading);

        chipFilterAll = findViewById(R.id.chipFilterAll);
        chipFilterOpen = findViewById(R.id.chipFilterOpen);
        chipFilterClosed = findViewById(R.id.chipFilterClosed);
    }

    private void setupRecyclerViewAndListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        adapter = new ConversationAdapter(this);
        if (rvConversations != null) {
            rvConversations.setAdapter(adapter);
        }

        if (etSearchConversation != null) {
            etSearchConversation.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterConversations();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        if (chipFilterAll != null) {
            chipFilterAll.setOnClickListener(v -> {
                selectedStatusFilter = "ALL";
                updateFilterChipsUI();
                filterConversations();
            });
        }

        if (chipFilterOpen != null) {
            chipFilterOpen.setOnClickListener(v -> {
                selectedStatusFilter = "OPEN";
                updateFilterChipsUI();
                filterConversations();
            });
        }

        if (chipFilterClosed != null) {
            chipFilterClosed.setOnClickListener(v -> {
                selectedStatusFilter = "CLOSED";
                updateFilterChipsUI();
                filterConversations();
            });
        }

        chatsRef = FirebaseDatabase.getInstance().getReference("chats");
        listenRealtimeConversations();
    }

    private void updateFilterChipsUI() {
        if (chipFilterAll != null) {
            chipFilterAll.setBackgroundResource("ALL".equals(selectedStatusFilter) ? R.drawable.bg_button_red_pill : R.drawable.bg_chip_unselected);
            chipFilterAll.setTextColor("ALL".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#334155"));
        }
        if (chipFilterOpen != null) {
            chipFilterOpen.setBackgroundResource("OPEN".equals(selectedStatusFilter) ? R.drawable.bg_button_red_pill : R.drawable.bg_chip_unselected);
            chipFilterOpen.setTextColor("OPEN".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#334155"));
        }
        if (chipFilterClosed != null) {
            chipFilterClosed.setBackgroundResource("CLOSED".equals(selectedStatusFilter) ? R.drawable.bg_button_red_pill : R.drawable.bg_chip_unselected);
            chipFilterClosed.setTextColor("CLOSED".equals(selectedStatusFilter) ? Color.WHITE : Color.parseColor("#334155"));
        }
    }

    private void listenRealtimeConversations() {
        if (pbConversationsLoading != null) pbConversationsLoading.setVisibility(View.VISIBLE);

        chatsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (pbConversationsLoading != null) pbConversationsLoading.setVisibility(View.GONE);

                List<Conversation> list = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            Conversation conv = child.getValue(Conversation.class);
                            if (conv != null) {
                                if (conv.getCustomerId() == null || conv.getCustomerId().isEmpty()) {
                                    conv.setCustomerId(child.getKey());
                                }
                                list.add(conv);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing conversation: " + e.getMessage());
                        }
                    }
                }

                // Sort newest conversation first by lastTime descending
                Collections.sort(list, (o1, o2) -> Long.compare(o2.getLastTime(), o1.getLastTime()));
                allConversations = list;

                filterConversations();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (pbConversationsLoading != null) pbConversationsLoading.setVisibility(View.GONE);
                Toast.makeText(StaffChatListActivity.this, "Lỗi kết nối Firebase: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        chatsRef.addValueEventListener(chatsListener);
    }

    private void filterConversations() {
        String query = etSearchConversation != null ? etSearchConversation.getText().toString() : "";
        String cleanQuery = query.trim().toLowerCase(Locale.ROOT);
        List<Conversation> filtered = new ArrayList<>();

        for (Conversation conv : allConversations) {
            boolean nameMatches = cleanQuery.isEmpty() || conv.getCustomerName().toLowerCase(Locale.ROOT).contains(cleanQuery);
            boolean statusMatches = true;

            if ("OPEN".equals(selectedStatusFilter)) {
                statusMatches = !"closed".equalsIgnoreCase(conv.getStatus());
            } else if ("CLOSED".equals(selectedStatusFilter)) {
                statusMatches = "closed".equalsIgnoreCase(conv.getStatus());
            }

            if (nameMatches && statusMatches) {
                filtered.add(conv);
            }
        }

        adapter.setConversations(filtered);

        if (filtered.isEmpty()) {
            if (rvConversations != null) rvConversations.setVisibility(View.GONE);
            if (layoutEmptyConversations != null) layoutEmptyConversations.setVisibility(View.VISIBLE);
        } else {
            if (rvConversations != null) rvConversations.setVisibility(View.VISIBLE);
            if (layoutEmptyConversations != null) layoutEmptyConversations.setVisibility(View.GONE);
        }
    }

    @Override
    public void onConversationClick(Conversation conversation) {
        if (conversation == null) return;

        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_CUSTOMER_ID, conversation.getCustomerId());
        intent.putExtra(ChatActivity.EXTRA_CUSTOMER_NAME, conversation.getCustomerName());
        intent.putExtra(ChatActivity.EXTRA_IS_STAFF, true);
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (chatsRef != null && chatsListener != null) {
            chatsRef.removeEventListener(chatsListener);
        }
    }
}
