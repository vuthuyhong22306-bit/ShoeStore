package com.example.shoestore.ui.adapter;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Review;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ProductReviewAdapter extends RecyclerView.Adapter<ProductReviewAdapter.ReviewViewHolder> {

    public interface OnReviewActionListener {
        void onEditReview(Review review);
        void onDeleteReview(Review review);
    }

    private List<Review> reviews = new ArrayList<>();
    private int currentUserId = -1;
    private final OnReviewActionListener listener;

    public ProductReviewAdapter(int currentUserId, OnReviewActionListener listener) {
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public void setCurrentUserId(int currentUserId) {
        this.currentUserId = currentUserId;
    }

    public void setReviews(List<Review> reviews) {
        this.reviews = reviews != null ? reviews : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_customer_review, parent, false);
        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        holder.bind(reviews.get(position));
    }

    @Override
    public int getItemCount() {
        return reviews.size();
    }

    class ReviewViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvReviewerName;
        private final TextView tvVerifiedBadge;
        private final TextView tvRatingStars;
        private final TextView tvReviewComment;
        private final TextView tvVariantInfo;
        private final View btnToggleHide; // Used as "Sửa"
        private final View btnDeleteReview; // Used as "Xóa"
        private final View layoutRatingStars;
        private final TextView tvHiddenBadge;

        public ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            tvReviewerName = itemView.findViewById(R.id.tvReviewerName);
            tvVerifiedBadge = itemView.findViewById(R.id.tvVerifiedBadge);
            tvRatingStars = itemView.findViewById(R.id.tvRatingStars);
            tvReviewComment = itemView.findViewById(R.id.tvReviewComment);
            tvVariantInfo = itemView.findViewById(R.id.tvVariantInfo);
            btnToggleHide = itemView.findViewById(R.id.btnToggleHide);
            btnDeleteReview = itemView.findViewById(R.id.btnDeleteReview);
            layoutRatingStars = itemView.findViewById(R.id.layoutRatingStars);
            tvHiddenBadge = itemView.findViewById(R.id.tvHiddenBadge);
        }

        public void bind(Review review) {
            if (review == null) return;

            String name = review.getUserName() != null && !review.getUserName().trim().isEmpty()
                    ? review.getUserName()
                    : "Khách hàng";
            if (tvReviewerName != null) tvReviewerName.setText(escapeHtml(name));
            if (tvVerifiedBadge != null) tvVerifiedBadge.setVisibility(View.VISIBLE);

            int ratingInt = Math.max(1, Math.min(5, Math.round(review.getRating())));
            StringBuilder stars = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                if (i < ratingInt) {
                    stars.append("★");
                } else {
                    stars.append("☆");
                }
            }
            if (tvRatingStars != null) tvRatingStars.setText(stars.toString());

            if (review.isHidden()) {
                if (tvReviewComment != null) {
                    tvReviewComment.setText("[Nội dung đánh giá không phù hợp]");
                    tvReviewComment.setTextColor(android.graphics.Color.parseColor("#64748B"));
                }
                if (tvHiddenBadge != null) tvHiddenBadge.setVisibility(View.VISIBLE);
            } else {
                if (tvReviewComment != null) {
                    String comment = review.getComment() != null ? review.getComment() : "";
                    tvReviewComment.setText(escapeHtml(comment));
                    tvReviewComment.setTextColor(android.graphics.Color.parseColor("#0F172A"));
                }
                if (tvHiddenBadge != null) tvHiddenBadge.setVisibility(View.GONE);
            }

            // Date & Variant Info
            long ts = review.getTimestamp() > 0 ? review.getTimestamp() : System.currentTimeMillis();
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            String dateStr = sdf.format(new Date(ts));
            String variant = review.getVariantInfo() != null && !review.getVariantInfo().isEmpty()
                    ? review.getVariantInfo()
                    : "";
            String fullInfo = variant.isEmpty() ? dateStr : variant + " · " + dateStr;
            if (tvVariantInfo != null) tvVariantInfo.setText(fullInfo);

            // Show edit/delete buttons only if review belongs to current user
            boolean isMyReview = currentUserId > 0 && currentUserId == review.getUserId();
            if (isMyReview) {
                if (btnToggleHide != null) {
                    btnToggleHide.setVisibility(View.VISIBLE);
                    ((TextView) btnToggleHide).setText("Sửa");
                    btnToggleHide.setOnClickListener(v -> {
                        if (listener != null) listener.onEditReview(review);
                    });
                }
                if (btnDeleteReview != null) {
                    btnDeleteReview.setVisibility(View.VISIBLE);
                    btnDeleteReview.setOnClickListener(v -> {
                        if (listener != null) listener.onDeleteReview(review);
                    });
                }
            } else {
                if (btnToggleHide != null) btnToggleHide.setVisibility(View.GONE);
                if (btnDeleteReview != null) btnDeleteReview.setVisibility(View.GONE);
            }
        }

        private String escapeHtml(String input) {
            if (input == null) return "";
            return input.replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("\"", "&quot;")
                        .replace("'", "&#39;");
        }
    }
}
