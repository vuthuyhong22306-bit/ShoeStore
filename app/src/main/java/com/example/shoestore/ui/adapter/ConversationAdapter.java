package com.example.shoestore.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Conversation;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.ConversationViewHolder> {

    public interface OnConversationClickListener {
        void onConversationClick(Conversation conversation);
    }

    private List<Conversation> list = new ArrayList<>();
    private final OnConversationClickListener listener;

    public ConversationAdapter(OnConversationClickListener listener) {
        this.listener = listener;
    }

    public void setConversations(List<Conversation> conversations) {
        this.list = conversations != null ? conversations : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ConversationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new ConversationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ConversationViewHolder holder, int position) {
        if (position >= 0 && position < list.size()) {
            holder.bind(list.get(position));
        }
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    class ConversationViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvAvatar;
        private final TextView tvCustomerName;
        private final TextView tvLastMessage;
        private final TextView tvLastTime;
        private final TextView tvUnreadBadge;
        private final TextView tvClosedStatusBadge;

        public ConversationViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tvAvatar);
            tvCustomerName = itemView.findViewById(R.id.tvCustomerName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvLastTime = itemView.findViewById(R.id.tvLastTime);
            tvUnreadBadge = itemView.findViewById(R.id.tvUnreadBadge);
            tvClosedStatusBadge = itemView.findViewById(R.id.tvClosedStatusBadge);
        }

        public void bind(Conversation item) {
            String name = item.getCustomerName();
            if (tvCustomerName != null) tvCustomerName.setText(name);

            if (tvAvatar != null) {
                String initial = (name != null && !name.trim().isEmpty()) ? name.trim().substring(0, 1).toUpperCase(Locale.ROOT) : "K";
                tvAvatar.setText(initial);
            }

            if (tvLastMessage != null) {
                tvLastMessage.setText(item.getLastMessage());
            }

            if (tvLastTime != null) {
                tvLastTime.setText(getFormattedTime(item.getLastTime()));
            }

            int unread = item.getUnreadForStaff();
            if (tvUnreadBadge != null) {
                if (unread > 0) {
                    tvUnreadBadge.setVisibility(View.VISIBLE);
                    tvUnreadBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
                } else {
                    tvUnreadBadge.setVisibility(View.GONE);
                }
            }

            if (tvClosedStatusBadge != null) {
                if ("closed".equalsIgnoreCase(item.getStatus())) {
                    tvClosedStatusBadge.setVisibility(View.VISIBLE);
                } else {
                    tvClosedStatusBadge.setVisibility(View.GONE);
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onConversationClick(item);
                }
            });
        }

        private String getFormattedTime(long timestamp) {
            if (timestamp <= 0) return "";
            long now = System.currentTimeMillis();
            long diff = now - timestamp;
            long seconds = diff / 1000;
            long minutes = seconds / 60;
            long hours = minutes / 60;
            long days = hours / 24;

            if (seconds < 60) return "Vừa xong";
            if (minutes < 60) return minutes + "m";
            if (hours < 24) return hours + "h";
            if (days < 7) return days + "d";

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM", Locale.getDefault());
            return sdf.format(new Date(timestamp));
        }
    }
}
