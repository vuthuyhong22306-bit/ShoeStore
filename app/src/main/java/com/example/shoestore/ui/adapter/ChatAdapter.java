package com.example.shoestore.ui.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.example.shoestore.model.ChatMessage;
import com.google.android.material.card.MaterialCardView;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    public interface OnProductMessageClickListener {
        void onProductMessageClick(int productId);
    }

    private List<ChatMessage> messages = new ArrayList<>();
    private String currentRole = "customer"; // "customer" | "staff"
    private final OnProductMessageClickListener productClickListener;

    public ChatAdapter(String currentRole, OnProductMessageClickListener productClickListener) {
        this.currentRole = currentRole != null ? currentRole.toLowerCase(Locale.ROOT) : "customer";
        this.productClickListener = productClickListener;
    }

    public void setMessages(List<ChatMessage> list) {
        this.messages = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_message, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        if (position >= 0 && position < messages.size()) {
            ChatMessage currentMsg = messages.get(position);
            ChatMessage prevMsg = position > 0 ? messages.get(position - 1) : null;
            holder.bind(currentMsg, prevMsg);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    class ChatViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvDateHeader;
        private final LinearLayout layoutMessageRow;
        private final TextView tvAvatar;
        private final LinearLayout layoutBubbleWrapper;
        private final TextView tvSenderName;
        private final TextView tvSystemMessage;
        private final MaterialCardView cardProductMessage;
        private final ImageView ivProductThumb;
        private final TextView tvProductTitle;
        private final TextView tvProductPrice;
        private final MaterialCardView cardImageMessage;
        private final ImageView ivMessageImage;
        private final TextView tvMessageText;
        private final View layoutTimeAndRead;
        private final TextView tvTime;
        private final TextView tvReadStatus;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
            layoutMessageRow = itemView.findViewById(R.id.layoutMessageRow);
            tvAvatar = itemView.findViewById(R.id.tvAvatar);
            layoutBubbleWrapper = itemView.findViewById(R.id.layoutBubbleWrapper);
            tvSenderName = itemView.findViewById(R.id.tvSenderName);
            tvSystemMessage = itemView.findViewById(R.id.tvSystemMessage);
            cardProductMessage = itemView.findViewById(R.id.cardProductMessage);
            ivProductThumb = itemView.findViewById(R.id.ivProductThumb);
            tvProductTitle = itemView.findViewById(R.id.tvProductTitle);
            tvProductPrice = itemView.findViewById(R.id.tvProductPrice);
            cardImageMessage = itemView.findViewById(R.id.cardImageMessage);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            tvMessageText = itemView.findViewById(R.id.tvMessageText);
            layoutTimeAndRead = itemView.findViewById(R.id.layoutTimeAndRead);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvReadStatus = itemView.findViewById(R.id.tvReadStatus);
        }

        public void bind(ChatMessage item, ChatMessage prevItem) {
            Context context = itemView.getContext();

            // Date Header Check
            if (shouldShowDateHeader(item, prevItem)) {
                if (tvDateHeader != null) {
                    tvDateHeader.setVisibility(View.VISIBLE);
                    tvDateHeader.setText(getFormattedDateHeader(item.getTimestamp()));
                }
            } else {
                if (tvDateHeader != null) tvDateHeader.setVisibility(View.GONE);
            }

            String type = item.getType() != null ? item.getType().toLowerCase(Locale.ROOT) : "text";

            // System Message Handling
            if ("system".equalsIgnoreCase(type)) {
                if (layoutMessageRow != null) layoutMessageRow.setGravity(Gravity.CENTER_HORIZONTAL);
                if (tvAvatar != null) tvAvatar.setVisibility(View.GONE);
                if (tvSenderName != null) tvSenderName.setVisibility(View.GONE);
                if (cardProductMessage != null) cardProductMessage.setVisibility(View.GONE);
                if (cardImageMessage != null) cardImageMessage.setVisibility(View.GONE);
                if (tvMessageText != null) tvMessageText.setVisibility(View.GONE);
                if (layoutTimeAndRead != null) layoutTimeAndRead.setVisibility(View.GONE);

                if (tvSystemMessage != null) {
                    tvSystemMessage.setVisibility(View.VISIBLE);
                    tvSystemMessage.setText(item.getContent());
                }
                return;
            } else {
                if (tvSystemMessage != null) tvSystemMessage.setVisibility(View.GONE);
                if (layoutTimeAndRead != null) layoutTimeAndRead.setVisibility(View.VISIBLE);
            }

            // Determine if message was sent by ME or OTHER party
            String senderRole = item.getSenderRole() != null ? item.getSenderRole().toLowerCase(Locale.ROOT) : "customer";
            boolean isMe = senderRole.equalsIgnoreCase(currentRole);

            if (isMe) {
                if (layoutMessageRow != null) layoutMessageRow.setGravity(Gravity.END);
                if (tvAvatar != null) tvAvatar.setVisibility(View.GONE);
                if (tvSenderName != null) tvSenderName.setVisibility(View.GONE);

                if (tvMessageText != null) {
                    tvMessageText.setBackgroundResource(R.drawable.bg_button_red_pill);
                    tvMessageText.setTextColor(Color.WHITE);
                }
            } else {
                if (layoutMessageRow != null) layoutMessageRow.setGravity(Gravity.START);
                if (tvAvatar != null) {
                    tvAvatar.setVisibility(View.VISIBLE);
                    String name = item.getSenderName() != null && !item.getSenderName().isEmpty() ? item.getSenderName() : "S";
                    tvAvatar.setText(name.substring(0, 1).toUpperCase(Locale.ROOT));
                }
                if (tvSenderName != null) {
                    tvSenderName.setVisibility(View.VISIBLE);
                    tvSenderName.setText(item.getSenderName() != null && !item.getSenderName().isEmpty() ? item.getSenderName() : "Hỗ trợ");
                }

                if (tvMessageText != null) {
                    tvMessageText.setBackgroundResource(R.drawable.bg_input_pill_outlined);
                    tvMessageText.setTextColor(Color.parseColor("#0F172A"));
                }
            }

            // Content Type Handling
            if ("product".equalsIgnoreCase(type)) {
                if (cardProductMessage != null) cardProductMessage.setVisibility(View.VISIBLE);
                if (cardImageMessage != null) cardImageMessage.setVisibility(View.GONE);
                if (tvMessageText != null) {
                    if (item.getContent() != null && !item.getContent().isEmpty()) {
                        tvMessageText.setVisibility(View.VISIBLE);
                        tvMessageText.setText(item.getContent());
                    } else {
                        tvMessageText.setVisibility(View.GONE);
                    }
                }

                if (tvProductTitle != null) tvProductTitle.setText(item.getProductName());
                DecimalFormat df = new DecimalFormat("#,###");
                if (tvProductPrice != null) tvProductPrice.setText(df.format(item.getProductPrice()).replace(',', '.') + "đ");

                if (ivProductThumb != null) {
                    Glide.with(context)
                            .load(item.getProductImage())
                            .placeholder(R.drawable.ic_sneaker_placeholder)
                            .error(R.drawable.ic_sneaker_placeholder)
                            .into(ivProductThumb);
                }

                if (cardProductMessage != null) {
                    cardProductMessage.setOnClickListener(v -> {
                        if (productClickListener != null && item.getProductId() > 0) {
                            productClickListener.onProductMessageClick(item.getProductId());
                        }
                    });
                }
            } else if ("image".equalsIgnoreCase(type)) {
                if (cardProductMessage != null) cardProductMessage.setVisibility(View.GONE);
                if (cardImageMessage != null) cardImageMessage.setVisibility(View.VISIBLE);
                if (tvMessageText != null) tvMessageText.setVisibility(View.GONE);

                String imgContent = item.getContent();
                if (imgContent != null && imgContent.startsWith("data:image")) {
                    try {
                        String base64Data = imgContent.substring(imgContent.indexOf(",") + 1);
                        byte[] decodedBytes = Base64.decode(base64Data, Base64.DEFAULT);
                        Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                        if (ivMessageImage != null) ivMessageImage.setImageBitmap(bitmap);
                    } catch (Exception e) {
                        if (ivMessageImage != null) {
                            Glide.with(context).load(imgContent).into(ivMessageImage);
                        }
                    }
                } else if (ivMessageImage != null) {
                    Glide.with(context).load(imgContent).into(ivMessageImage);
                }
            } else {
                // Text Message
                if (cardProductMessage != null) cardProductMessage.setVisibility(View.GONE);
                if (cardImageMessage != null) cardImageMessage.setVisibility(View.GONE);
                if (tvMessageText != null) {
                    tvMessageText.setVisibility(View.VISIBLE);
                    tvMessageText.setText(item.getContent());
                }
            }

            // Timestamp Format (e.g. 14:25)
            if (tvTime != null) {
                SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                tvTime.setText(timeFormat.format(new Date(item.getTimestamp())));
            }

            // Read Status (shown on my last message)
            if (tvReadStatus != null) {
                if (isMe) {
                    tvReadStatus.setVisibility(View.VISIBLE);
                    tvReadStatus.setText(item.isRead() ? "• Đã xem" : "• Đã gửi");
                } else {
                    tvReadStatus.setVisibility(View.GONE);
                }
            }
        }

        private boolean shouldShowDateHeader(ChatMessage current, ChatMessage prev) {
            if (prev == null) return true;
            SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());
            return !sdf.format(new Date(current.getTimestamp())).equals(sdf.format(new Date(prev.getTimestamp())));
        }

        private String getFormattedDateHeader(long timestamp) {
            SimpleDateFormat dayFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            String dateStr = dayFormat.format(new Date(timestamp));
            String todayStr = dayFormat.format(new Date());

            if (dateStr.equals(todayStr)) {
                return "Hôm nay";
            }
            return dateStr;
        }
    }
}
