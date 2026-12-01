package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.model.Review;
import com.example.shoestore.repository.ReviewRepository;
import com.example.shoestore.utils.SharedPrefManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CustomerReviewsActivity extends AppCompatActivity {

    private ImageView btnBack;
    private RecyclerView rvReviews;
    private View layoutEmpty;

    private ReviewRepository reviewRepository;
    private CustomerReviewAdapter adapter;
    private int userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
            Toast.makeText(this, "Vui lòng đăng nhập để xem đánh giá", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_customer_reviews);

        btnBack = findViewById(R.id.btnBack);
        rvReviews = findViewById(R.id.rvReviews);
        layoutEmpty = findViewById(R.id.layoutEmpty);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        userId = SharedPrefManager.getInstance(this).getUserId();
        reviewRepository = new ReviewRepository(getApplication());
        adapter = new CustomerReviewAdapter();
        if (rvReviews != null) {
            rvReviews.setAdapter(adapter);
        }

        reviewRepository.getReviewsByUser(userId).observe(this, reviews -> {
            if (reviews != null && !reviews.isEmpty()) {
                adapter.setReviews(reviews);
                if (rvReviews != null) rvReviews.setVisibility(View.VISIBLE);
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.GONE);
            } else {
                adapter.setReviews(null);
                if (rvReviews != null) rvReviews.setVisibility(View.GONE);
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private static class CustomerReviewAdapter extends RecyclerView.Adapter<CustomerReviewAdapter.ViewHolder> {
        private List<Review> reviews = new ArrayList<>();

        public void setReviews(List<Review> list) {
            this.reviews = list != null ? list : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_review, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Review r = reviews.get(position);
            holder.bind(r);
        }

        @Override
        public int getItemCount() {
            return reviews.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvReviewerName;
            TextView tvRatingStars;
            TextView tvReviewComment;
            TextView tvVariantInfo;
            View btnToggleHide;
            View btnDeleteReview;

            ViewHolder(View itemView) {
                super(itemView);
                tvReviewerName = itemView.findViewById(R.id.tvReviewerName);
                tvRatingStars = itemView.findViewById(R.id.tvRatingStars);
                tvReviewComment = itemView.findViewById(R.id.tvReviewComment);
                tvVariantInfo = itemView.findViewById(R.id.tvVariantInfo);
                btnToggleHide = itemView.findViewById(R.id.btnToggleHide);
                btnDeleteReview = itemView.findViewById(R.id.btnDeleteReview);

                // Hide admin management buttons on customer screen
                if (btnToggleHide != null) btnToggleHide.setVisibility(View.GONE);
                if (btnDeleteReview != null) btnDeleteReview.setVisibility(View.GONE);
            }

            void bind(Review r) {
                if (tvReviewerName != null) {
                    tvReviewerName.setText(r.getProductName() != null && !r.getProductName().isEmpty() ? r.getProductName() : "Đánh giá sản phẩm");
                }
                if (tvRatingStars != null) {
                    int stars = Math.round(r.getRating());
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < stars; i++) sb.append("★");
                    tvRatingStars.setText(sb.toString());
                }
                if (tvReviewComment != null) {
                    tvReviewComment.setText(r.getComment() != null ? r.getComment() : "");
                }
                if (tvVariantInfo != null) {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                    String dateStr = r.getTimestamp() > 0 ? sdf.format(new Date(r.getTimestamp())) : "";
                    String varStr = r.getVariantInfo() != null ? r.getVariantInfo() : "";
                    String info = (!varStr.isEmpty() ? varStr + " · " : "") + dateStr;
                    tvVariantInfo.setText(info);
                }
            }
        }
    }
}
