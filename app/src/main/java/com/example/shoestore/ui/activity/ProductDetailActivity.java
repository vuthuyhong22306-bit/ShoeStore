package com.example.shoestore.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.example.shoestore.model.CartItem;
import com.example.shoestore.model.Product;
import com.example.shoestore.model.Review;
import com.example.shoestore.repository.CartRepository;
import com.example.shoestore.repository.FavoriteRepository;
import com.example.shoestore.repository.OrderRepository;
import com.example.shoestore.repository.ProductRepository;
import com.example.shoestore.repository.ReviewRepository;
import com.example.shoestore.ui.adapter.ProductReviewAdapter;
import com.example.shoestore.utils.GuestDataManager;
import com.example.shoestore.utils.SharedPrefManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProductDetailActivity extends AppCompatActivity {
    private ProductRepository productRepository;
    private CartRepository cartRepository;
    private FavoriteRepository favoriteRepository;
    private ReviewRepository reviewRepository;
    private OrderRepository orderRepository;
    private Product currentProduct;
    private String selectedSize = "";
    private String selectedColor = "";
    private int quantity = 1;
    private boolean isFavorite = false;

    private ImageView ivProduct;
    private Toolbar toolbar;
    private TextView tvProductName;
    private TextView tvProductPrice;
    private TextView tvProductDescription;
    private ChipGroup chipGroupSizes;
    private ChipGroup chipGroupColors;
    private TextView tvStock;
    private View btnAddToCart;
    private View btnBuyNow;

    private FrameLayout btnBack;
    private FrameLayout btnFavorite;
    private ImageView ivFavorite;
    private FrameLayout btnHeaderCart;
    private TextView tvCartBadge;
    private TextView tvPageIndicator;
    private TextView tvRating;
    private TextView tvRatingCount;

    private ImageView btnMinus;
    private ImageView btnPlus;
    private TextView tvQuantity;

    private FrameLayout thumb1, thumb2, thumb3, thumb4, thumb5;
    private ImageView ivThumb1, ivThumb2, ivThumb3, ivThumb4, ivThumb5;

    // Product Review UI Elements
    private TextView tvReviewSectionAvg;
    private RatingBar ratingBarSummary;
    private TextView tvReviewSectionTotal;
    private ProgressBar progressStar5, progressStar4, progressStar3, progressStar2, progressStar1;
    private TextView tvCountStar5, tvCountStar4, tvCountStar3, tvCountStar2, tvCountStar1;

    private View cardLoginPrompt;
    private View cardNotPurchasedPrompt;
    private View btnLoginToReview;

    private View cardReviewForm;
    private TextView tvReviewFormTitle;
    private RatingBar ratingBarInput;
    private EditText etReviewComment;
    private TextView tvReviewFormError;
    private View btnSubmitReview;
    private View btnDeleteUserReview;

    private TextView tvEmptyReviews;
    private RecyclerView rvProductReviews;
    private ProductReviewAdapter reviewAdapter;
    private Review userExistingReview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_detail);

        ivProduct = findViewById(R.id.ivProduct);
        toolbar = findViewById(R.id.toolbar);
        tvProductName = findViewById(R.id.tvProductName);
        tvProductPrice = findViewById(R.id.tvProductPrice);
        tvProductDescription = findViewById(R.id.tvProductDescription);
        chipGroupSizes = findViewById(R.id.chipGroupSizes);
        chipGroupColors = findViewById(R.id.chipGroupColors);
        tvStock = findViewById(R.id.tvStock);
        btnAddToCart = findViewById(R.id.btnAddToCart);
        btnBuyNow = findViewById(R.id.btnBuyNow);

        btnBack = findViewById(R.id.btnBack);
        btnFavorite = findViewById(R.id.btnFavorite);
        ivFavorite = findViewById(R.id.ivFavorite);
        btnHeaderCart = findViewById(R.id.btnHeaderCart);
        tvCartBadge = findViewById(R.id.tvCartBadge);
        tvPageIndicator = findViewById(R.id.tvPageIndicator);
        tvRating = findViewById(R.id.tvRating);
        tvRatingCount = findViewById(R.id.tvRatingCount);

        btnMinus = findViewById(R.id.btnMinus);
        btnPlus = findViewById(R.id.btnPlus);
        tvQuantity = findViewById(R.id.tvQuantity);

        thumb1 = findViewById(R.id.thumb1);
        thumb2 = findViewById(R.id.thumb2);
        thumb3 = findViewById(R.id.thumb3);
        thumb4 = findViewById(R.id.thumb4);
        thumb5 = findViewById(R.id.thumb5);

        ivThumb1 = findViewById(R.id.ivThumb1);
        ivThumb2 = findViewById(R.id.ivThumb2);
        ivThumb3 = findViewById(R.id.ivThumb3);
        ivThumb4 = findViewById(R.id.ivThumb4);
        ivThumb5 = findViewById(R.id.ivThumb5);

        // Product Review Views
        tvReviewSectionAvg = findViewById(R.id.tvReviewSectionAvg);
        ratingBarSummary = findViewById(R.id.ratingBarSummary);
        tvReviewSectionTotal = findViewById(R.id.tvReviewSectionTotal);

        progressStar5 = findViewById(R.id.progressStar5);
        progressStar4 = findViewById(R.id.progressStar4);
        progressStar3 = findViewById(R.id.progressStar3);
        progressStar2 = findViewById(R.id.progressStar2);
        progressStar1 = findViewById(R.id.progressStar1);

        tvCountStar5 = findViewById(R.id.tvCountStar5);
        tvCountStar4 = findViewById(R.id.tvCountStar4);
        tvCountStar3 = findViewById(R.id.tvCountStar3);
        tvCountStar2 = findViewById(R.id.tvCountStar2);
        tvCountStar1 = findViewById(R.id.tvCountStar1);

        cardLoginPrompt = findViewById(R.id.cardLoginPrompt);
        cardNotPurchasedPrompt = findViewById(R.id.cardNotPurchasedPrompt);
        btnLoginToReview = findViewById(R.id.btnLoginToReview);

        cardReviewForm = findViewById(R.id.cardReviewForm);
        tvReviewFormTitle = findViewById(R.id.tvReviewFormTitle);
        ratingBarInput = findViewById(R.id.ratingBarInput);
        etReviewComment = findViewById(R.id.etReviewComment);
        tvReviewFormError = findViewById(R.id.tvReviewFormError);
        btnSubmitReview = findViewById(R.id.btnSubmitReview);
        btnDeleteUserReview = findViewById(R.id.btnDeleteUserReview);

        tvEmptyReviews = findViewById(R.id.tvEmptyReviews);
        rvProductReviews = findViewById(R.id.rvProductReviews);

        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                toolbar.setNavigationOnClickListener(v -> finish());
            }
        }

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Header rating click to smooth scroll to review section
        View.OnClickListener scrollToReviews = v -> {
            NestedScrollView scrollView = findViewById(R.id.scrollView);
            View layoutReviewSection = findViewById(R.id.layoutReviewSection);
            if (scrollView != null && layoutReviewSection != null) {
                scrollView.smoothScrollTo(0, layoutReviewSection.getTop());
            }
        };
        if (tvRating != null) tvRating.setOnClickListener(scrollToReviews);
        if (tvRatingCount != null) tvRatingCount.setOnClickListener(scrollToReviews);

        View btnSupport247 = findViewById(R.id.btnSupport247);
        if (btnSupport247 != null) {
            btnSupport247.setOnClickListener(v -> {
                if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                    if (currentProduct != null) {
                        GuestDataManager.getInstance(this).savePendingAction("CHAT_SUPPORT", "CHAT_SUPPORT", currentProduct.getId(), selectedSize, selectedColor, quantity, currentProduct.getPrice());
                    }
                    Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                    startActivity(intent);
                    return;
                }

                Intent intent = new Intent(ProductDetailActivity.this, ChatActivity.class);
                if (currentProduct != null) {
                    intent.putExtra(ChatActivity.EXTRA_PRODUCT_ID, currentProduct.getId());
                    intent.putExtra(ChatActivity.EXTRA_PRODUCT_NAME, currentProduct.getName());
                    intent.putExtra(ChatActivity.EXTRA_PRODUCT_IMAGE, currentProduct.getImage());
                    intent.putExtra(ChatActivity.EXTRA_PRODUCT_PRICE, currentProduct.getPrice());
                }
                startActivity(intent);
            });
        }

        int userId = SharedPrefManager.getInstance(this).getUserId();
        boolean isLoggedIn = SharedPrefManager.getInstance(this).isLoggedIn();

        cartRepository = new CartRepository(getApplication());
        productRepository = new ProductRepository(getApplication());
        favoriteRepository = new FavoriteRepository(getApplication());
        reviewRepository = new ReviewRepository(getApplication());
        orderRepository = new OrderRepository(getApplication());

        if (btnHeaderCart != null) {
            btnHeaderCart.setOnClickListener(v -> {
                if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                    GuestDataManager.getInstance(this).savePendingAction("MAIN", "NAV_CART", -1, "", "", 1, 0);
                    Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                    startActivity(intent);
                    return;
                }
                Intent intent = new Intent(ProductDetailActivity.this, CustomerMainActivity.class);
                intent.putExtra(LoginActivity.EXTRA_TARGET_TAB, R.id.nav_cart);
                intent.putExtra("NAVIGATE_TO", "CART");
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
        }

        if (tvCartBadge != null && isLoggedIn) {
            cartRepository.getCartItems(userId).observe(this, cartItems -> {
                if (cartItems != null && !cartItems.isEmpty()) {
                    int totalCount = 0;
                    for (CartItem item : cartItems) {
                        totalCount += item.getQuantity();
                    }
                    tvCartBadge.setText(String.valueOf(totalCount));
                    tvCartBadge.setVisibility(View.VISIBLE);
                } else {
                    tvCartBadge.setVisibility(View.GONE);
                }
            });
        } else if (tvCartBadge != null) {
            tvCartBadge.setVisibility(View.GONE);
        }

        if (btnMinus != null) {
            btnMinus.setOnClickListener(v -> {
                if (quantity > 1) {
                    quantity--;
                    if (tvQuantity != null) tvQuantity.setText(String.valueOf(quantity));
                }
            });
        }

        if (btnPlus != null) {
            btnPlus.setOnClickListener(v -> {
                int vStock = currentProduct != null ? currentProduct.getStockForVariant(selectedSize, selectedColor) : 0;
                if (currentProduct != null && quantity < vStock) {
                    quantity++;
                    if (tvQuantity != null) tvQuantity.setText(String.valueOf(quantity));
                } else if (currentProduct != null) {
                    Snackbar.make(findViewById(android.R.id.content), "Đã đạt số lượng tồn kho tối đa", Snackbar.LENGTH_SHORT).show();
                }
            });
        }

        // Initialize Review Adapter
        if (rvProductReviews != null) {
            rvProductReviews.setLayoutManager(new LinearLayoutManager(this));
            reviewAdapter = new ProductReviewAdapter(userId, new ProductReviewAdapter.OnReviewActionListener() {
                @Override
                public void onEditReview(Review review) {
                    if (cardReviewForm != null && cardReviewForm.getVisibility() == View.VISIBLE) {
                        if (ratingBarInput != null) ratingBarInput.setRating(review.getRating());
                        if (etReviewComment != null) etReviewComment.setText(review.getComment());
                        scrollToReviews.onClick(null);
                    }
                }

                @Override
                public void onDeleteReview(Review review) {
                    new AlertDialog.Builder(ProductDetailActivity.this)
                            .setTitle("Xóa đánh giá")
                            .setMessage("Bạn có chắc chắn muốn xóa đánh giá của mình?")
                            .setPositiveButton("Xóa", (dialog, which) -> {
                                reviewRepository.deleteReview(review);
                                userExistingReview = null;
                                if (etReviewComment != null) {
                                    etReviewComment.setText("");
                                    etReviewComment.setTag(null);
                                }
                                if (ratingBarInput != null) ratingBarInput.setRating(5);
                                Toast.makeText(ProductDetailActivity.this, "Đã xóa đánh giá!", Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                }
            });
            rvProductReviews.setAdapter(reviewAdapter);
        }

        if (btnLoginToReview != null) {
            btnLoginToReview.setOnClickListener(v -> {
                if (currentProduct != null) {
                    GuestDataManager.getInstance(this).savePendingAction("PRODUCT_DETAIL", "REVIEW", currentProduct.getId(), selectedSize, selectedColor, 1, 0);
                }
                Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                startActivity(intent);
            });
        }

        int productId = getIntent().getIntExtra("PRODUCT_ID", -1);
        if (productId > 0) {
            // Check review permission (User must be logged in AND have purchased product)
            if (isLoggedIn) {
                orderRepository.hasUserPurchasedProduct(userId, productId).observe(this, purchaseCount -> {
                    boolean hasPurchased = purchaseCount != null && purchaseCount > 0;
                    if (cardLoginPrompt != null) cardLoginPrompt.setVisibility(View.GONE);
                    if (hasPurchased) {
                        if (cardNotPurchasedPrompt != null) cardNotPurchasedPrompt.setVisibility(View.GONE);
                        if (cardReviewForm != null) cardReviewForm.setVisibility(View.VISIBLE);
                    } else {
                        if (cardNotPurchasedPrompt != null) cardNotPurchasedPrompt.setVisibility(View.VISIBLE);
                        if (cardReviewForm != null) cardReviewForm.setVisibility(View.GONE);
                    }
                });
            } else {
                if (cardLoginPrompt != null) cardLoginPrompt.setVisibility(View.VISIBLE);
                if (cardNotPurchasedPrompt != null) cardNotPurchasedPrompt.setVisibility(View.GONE);
                if (cardReviewForm != null) cardReviewForm.setVisibility(View.GONE);
            }

            if (isLoggedIn) {
                favoriteRepository.isFavorite(userId, productId).observe(this, count -> {
                    isFavorite = (count != null && count > 0);
                    if (ivFavorite != null) {
                        ivFavorite.setImageResource(isFavorite ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
                        ivFavorite.setColorFilter(isFavorite ? 0xFFEF4444 : 0xFF0F172A);
                    }
                });
            } else {
                isFavorite = false;
                if (ivFavorite != null) {
                    ivFavorite.setImageResource(R.drawable.ic_heart_outline);
                    ivFavorite.setColorFilter(0xFF0F172A);
                }
            }

            if (btnFavorite != null) {
                btnFavorite.setOnClickListener(v -> {
                    if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                        GuestDataManager.getInstance(this).savePendingAction("PRODUCT_DETAIL", "TOGGLE_FAVORITE", productId, "", "", 1, 0);
                        Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                        startActivity(intent);
                        return;
                    }
                    favoriteRepository.toggleFavorite(userId, productId);
                    Snackbar.make(findViewById(android.R.id.content),
                            !isFavorite ? "Đã thêm vào yêu thích!" : "Đã xóa khỏi yêu thích!",
                            Snackbar.LENGTH_SHORT).show();
                });
            }

            // Observe Reviews Realtime
            reviewRepository.getReviewsByProduct(productId).observe(this, reviews -> {
                List<Review> validReviews = new ArrayList<>();
                float sumRating = 0;
                int count5 = 0, count4 = 0, count3 = 0, count2 = 0, count1 = 0;
                Review userReviewFound = null;

                if (reviews != null) {
                    for (Review r : reviews) {
                        if (!r.isHidden()) {
                            validReviews.add(r);
                            float rVal = r.getRating();
                            sumRating += rVal;

                            int starInt = Math.round(rVal);
                            if (starInt >= 5) count5++;
                            else if (starInt == 4) count4++;
                            else if (starInt == 3) count3++;
                            else if (starInt == 2) count2++;
                            else count1++;

                            if (isLoggedIn && r.getUserId() == userId) {
                                userReviewFound = r;
                            }
                        }
                    }
                }

                userExistingReview = userReviewFound;

                int totalCount = validReviews.size();
                if (totalCount > 0) {
                    float avg = sumRating / totalCount;
                    String avgStr = String.format(Locale.getDefault(), "%.1f", avg);

                    if (tvRating != null) tvRating.setText(avgStr);
                    if (tvRatingCount != null) tvRatingCount.setText("(" + totalCount + " đánh giá)");

                    if (tvReviewSectionAvg != null) tvReviewSectionAvg.setText(avgStr);
                    if (ratingBarSummary != null) ratingBarSummary.setRating(avg);
                    if (tvReviewSectionTotal != null) tvReviewSectionTotal.setText(totalCount + " đánh giá");

                    if (progressStar5 != null) progressStar5.setProgress((count5 * 100) / totalCount);
                    if (progressStar4 != null) progressStar4.setProgress((count4 * 100) / totalCount);
                    if (progressStar3 != null) progressStar3.setProgress((count3 * 100) / totalCount);
                    if (progressStar2 != null) progressStar2.setProgress((count2 * 100) / totalCount);
                    if (progressStar1 != null) progressStar1.setProgress((count1 * 100) / totalCount);

                    if (tvCountStar5 != null) tvCountStar5.setText(String.valueOf(count5));
                    if (tvCountStar4 != null) tvCountStar4.setText(String.valueOf(count4));
                    if (tvCountStar3 != null) tvCountStar3.setText(String.valueOf(count3));
                    if (tvCountStar2 != null) tvCountStar2.setText(String.valueOf(count2));
                    if (tvCountStar1 != null) tvCountStar1.setText(String.valueOf(count1));

                    if (tvEmptyReviews != null) tvEmptyReviews.setVisibility(View.GONE);
                    if (rvProductReviews != null) rvProductReviews.setVisibility(View.VISIBLE);
                } else {
                    if (tvRating != null) tvRating.setText("0.0");
                    if (tvRatingCount != null) tvRatingCount.setText("(Chưa có đánh giá)");

                    if (tvReviewSectionAvg != null) tvReviewSectionAvg.setText("0.0");
                    if (ratingBarSummary != null) ratingBarSummary.setRating(0);
                    if (tvReviewSectionTotal != null) tvReviewSectionTotal.setText("0 đánh giá");

                    if (progressStar5 != null) progressStar5.setProgress(0);
                    if (progressStar4 != null) progressStar4.setProgress(0);
                    if (progressStar3 != null) progressStar3.setProgress(0);
                    if (progressStar2 != null) progressStar2.setProgress(0);
                    if (progressStar1 != null) progressStar1.setProgress(0);

                    if (tvCountStar5 != null) tvCountStar5.setText("0");
                    if (tvCountStar4 != null) tvCountStar4.setText("0");
                    if (tvCountStar3 != null) tvCountStar3.setText("0");
                    if (tvCountStar2 != null) tvCountStar2.setText("0");
                    if (tvCountStar1 != null) tvCountStar1.setText("0");

                    if (tvEmptyReviews != null) tvEmptyReviews.setVisibility(View.VISIBLE);
                    if (rvProductReviews != null) rvProductReviews.setVisibility(View.GONE);
                }

                if (reviewAdapter != null) {
                    reviewAdapter.setReviews(validReviews);
                }

                // Update form according to user's existing review
                if (isLoggedIn) {
                    if (userExistingReview != null) {
                        if (tvReviewFormTitle != null) tvReviewFormTitle.setText("Sửa đánh giá của bạn");
                        if (ratingBarInput != null) ratingBarInput.setRating(userExistingReview.getRating());
                        if (etReviewComment != null && (etReviewComment.getText().toString().trim().isEmpty() || etReviewComment.getTag() == null)) {
                            etReviewComment.setText(userExistingReview.getComment());
                            etReviewComment.setTag("PREFILLED");
                        }
                        if (btnSubmitReview != null && btnSubmitReview instanceof TextView) {
                            ((TextView) btnSubmitReview).setText("Cập nhật đánh giá");
                        }
                        if (btnDeleteUserReview != null) btnDeleteUserReview.setVisibility(View.VISIBLE);
                    } else {
                        if (tvReviewFormTitle != null) tvReviewFormTitle.setText("Viết đánh giá của bạn");
                        if (btnSubmitReview != null && btnSubmitReview instanceof TextView) {
                            ((TextView) btnSubmitReview).setText("Gửi đánh giá");
                        }
                        if (btnDeleteUserReview != null) btnDeleteUserReview.setVisibility(View.GONE);
                    }
                }
            });
        }

        // Submit Review Button Click
        if (btnSubmitReview != null) {
            btnSubmitReview.setOnClickListener(v -> {
                if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                    Toast.makeText(this, "Vui lòng đăng nhập để gửi đánh giá", Toast.LENGTH_SHORT).show();
                    return;
                }

                float rating = ratingBarInput != null ? ratingBarInput.getRating() : 5;
                String comment = etReviewComment != null ? etReviewComment.getText().toString().trim() : "";

                if (rating < 1) {
                    if (tvReviewFormError != null) {
                        tvReviewFormError.setText("Vui lòng chọn số sao đánh giá (1 đến 5 sao)");
                        tvReviewFormError.setVisibility(View.VISIBLE);
                    }
                    return;
                }

                if (comment.isEmpty()) {
                    if (tvReviewFormError != null) {
                        tvReviewFormError.setText("Vui lòng nhập nội dung đánh giá");
                        tvReviewFormError.setVisibility(View.VISIBLE);
                    }
                    return;
                }

                if (comment.length() > 500) {
                    if (tvReviewFormError != null) {
                        tvReviewFormError.setText("Nội dung đánh giá tối đa 500 ký tự");
                        tvReviewFormError.setVisibility(View.VISIBLE);
                    }
                    return;
                }

                if (tvReviewFormError != null) tvReviewFormError.setVisibility(View.GONE);

                String userName = SharedPrefManager.getInstance(this).getUserName();
                if (userName == null || userName.trim().isEmpty()) {
                    userName = SharedPrefManager.getInstance(this).getUserEmail();
                }
                if (userName == null || userName.trim().isEmpty()) {
                    userName = "Khách hàng";
                }

                String variantStr = (selectedSize != null && !selectedSize.isEmpty() ? "Size " + selectedSize : "") +
                        (selectedColor != null && !selectedColor.isEmpty() ? " · " + selectedColor : "");

                if (userExistingReview != null) {
                    userExistingReview.setRating(rating);
                    userExistingReview.setComment(comment);
                    if (!variantStr.trim().isEmpty()) {
                        userExistingReview.setVariantInfo(variantStr);
                    }
                    userExistingReview.setTimestamp(System.currentTimeMillis());
                    reviewRepository.updateReview(userExistingReview);
                    Toast.makeText(this, "Đã cập nhật đánh giá thành công!", Toast.LENGTH_SHORT).show();
                } else if (currentProduct != null) {
                    Review newReview = new Review(
                            currentProduct.getId(),
                            currentProduct.getName(),
                            userId,
                            userName,
                            rating,
                            comment,
                            variantStr,
                            System.currentTimeMillis(),
                            false,
                            0
                    );
                    reviewRepository.insertReview(newReview);
                    Toast.makeText(this, "Cảm ơn bạn đã đánh giá sản phẩm!", Toast.LENGTH_SHORT).show();
                }

                if (etReviewComment != null) {
                    etReviewComment.clearFocus();
                }
            });
        }

        // Delete User Review Button Click
        if (btnDeleteUserReview != null) {
            btnDeleteUserReview.setOnClickListener(v -> {
                if (userExistingReview != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("Xóa đánh giá")
                            .setMessage("Bạn có chắc chắn muốn xóa đánh giá của mình?")
                            .setPositiveButton("Xóa", (dialog, which) -> {
                                reviewRepository.deleteReview(userExistingReview);
                                userExistingReview = null;
                                if (etReviewComment != null) {
                                    etReviewComment.setText("");
                                    etReviewComment.setTag(null);
                                }
                                if (ratingBarInput != null) ratingBarInput.setRating(5);
                                Toast.makeText(this, "Đã xóa đánh giá!", Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                }
            });
        }

        productRepository.getProductById(productId).observe(this, product -> {
            if (product != null) {
                currentProduct = product;
                displayProductDetails(product);
            }
        });

        if (btnAddToCart != null) {
            btnAddToCart.setOnClickListener(v -> {
                if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                    if (currentProduct != null) {
                        GuestDataManager.getInstance(this).savePendingAction("PRODUCT_DETAIL", "ADD_TO_CART", currentProduct.getId(), selectedSize, selectedColor, quantity, currentProduct.getPrice());
                    }
                    Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                    startActivity(intent);
                    return;
                }
                addToCart(null);
            });
        }

        if (btnBuyNow != null) {
            btnBuyNow.setOnClickListener(v -> {
                if (selectedSize == null || selectedSize.trim().isEmpty()) {
                    Toast.makeText(ProductDetailActivity.this, "Vui lòng chọn size", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (selectedColor == null || selectedColor.trim().isEmpty()) {
                    Toast.makeText(ProductDetailActivity.this, "Vui lòng chọn màu", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (currentProduct == null || currentProduct.getStockForVariant(selectedSize, selectedColor) <= 0) {
                    Toast.makeText(ProductDetailActivity.this, "Biến thể này đã hết hàng", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (!SharedPrefManager.getInstance(this).isLoggedIn()) {
                    GuestDataManager.getInstance(this).savePendingAction("CHECKOUT", "BUY_NOW", currentProduct.getId(), selectedSize, selectedColor, quantity, currentProduct.getPrice());
                    Toast.makeText(this, R.string.msg_please_login, Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ProductDetailActivity.this, LoginActivity.class);
                    startActivity(intent);
                    return;
                }

                Intent intent = new Intent(ProductDetailActivity.this, CheckoutActivity.class);
                intent.putExtra(CheckoutActivity.EXTRA_MODE, CheckoutActivity.MODE_BUY_NOW);
                intent.putExtra(CheckoutActivity.EXTRA_PRODUCT_ID, currentProduct.getId());
                intent.putExtra(CheckoutActivity.EXTRA_SIZE, selectedSize);
                intent.putExtra(CheckoutActivity.EXTRA_COLOR, selectedColor);
                intent.putExtra(CheckoutActivity.EXTRA_QUANTITY, quantity);
                intent.putExtra(CheckoutActivity.EXTRA_PRICE, currentProduct.getPrice());
                startActivity(intent);
            });
        }
    }

    private void updateVariantStockDisplay() {
        if (currentProduct == null) return;
        int variantStock = 0;
        if (selectedSize != null && !selectedSize.trim().isEmpty() && selectedColor != null && !selectedColor.trim().isEmpty()) {
            variantStock = currentProduct.getStockForVariant(selectedSize, selectedColor);
        } else {
            variantStock = currentProduct.getStock();
        }

        if (variantStock <= 0) {
            if (tvStock != null) {
                tvStock.setText("Hết hàng (0 đôi)");
                tvStock.setTextColor(0xFFD0343C);
            }
            quantity = 1;
            if (tvQuantity != null) tvQuantity.setText("1");
            if (btnAddToCart != null) {
                btnAddToCart.setEnabled(false);
                btnAddToCart.setAlpha(0.5f);
            }
            if (btnBuyNow != null) {
                btnBuyNow.setEnabled(false);
                btnBuyNow.setAlpha(0.5f);
            }
        } else {
            if (tvStock != null) {
                tvStock.setText("Tồn kho: " + variantStock);
                tvStock.setTextColor(0xFF475569);
            }
            if (quantity > variantStock) {
                quantity = variantStock;
            }
            if (quantity < 1) {
                quantity = 1;
            }
            if (tvQuantity != null) tvQuantity.setText(String.valueOf(quantity));

            if (btnAddToCart != null) {
                btnAddToCart.setEnabled(true);
                btnAddToCart.setAlpha(1.0f);
            }
            if (btnBuyNow != null) {
                btnBuyNow.setEnabled(true);
                btnBuyNow.setAlpha(1.0f);
            }
        }
    }

    private void displayProductDetails(Product product) {
        if (tvProductName != null) tvProductName.setText(product.getName());

        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale.Builder().setLanguage("vi").setRegion("VN").build());
        if (tvProductPrice != null) tvProductPrice.setText(formatter.format(product.getPrice()));
        if (tvProductDescription != null) tvProductDescription.setText(product.getDescription());

        String imageUrl = product.getImage();
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            imageUrl = "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=800&q=80";
        }

        if (ivProduct != null) {
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_sneaker_placeholder)
                    .error(R.drawable.ic_sneaker_placeholder)
                    .fitCenter()
                    .into(ivProduct);
        }

        setupThumbnails(imageUrl);
        setupSizeChips(product);
        setupColorChips(product);
        updateVariantStockDisplay();
    }

    private void setupThumbnails(String mainImageUrl) {
        ImageView[] thumbImageViews = new ImageView[]{ivThumb1, ivThumb2, ivThumb3, ivThumb4, ivThumb5};
        FrameLayout[] thumbFrames = new FrameLayout[]{thumb1, thumb2, thumb3, thumb4, thumb5};

        for (int i = 0; i < thumbImageViews.length; i++) {
            if (thumbImageViews[i] != null) {
                Glide.with(this)
                        .load(mainImageUrl)
                        .placeholder(R.drawable.ic_sneaker_placeholder)
                        .fitCenter()
                        .into(thumbImageViews[i]);
            }
        }

        for (int i = 0; i < thumbFrames.length; i++) {
            final int index = i;
            if (thumbFrames[i] != null) {
                thumbFrames[i].setOnClickListener(v -> {
                    for (int j = 0; j < thumbFrames.length; j++) {
                        if (thumbFrames[j] != null) {
                            thumbFrames[j].setBackgroundResource(j == index ? R.drawable.bg_thumbnail_selected : R.drawable.bg_thumbnail_unselected);
                        }
                    }
                    if (tvPageIndicator != null) {
                        tvPageIndicator.setText((index + 1) + "/5");
                    }
                });
            }
        }
    }

    private void setupSizeChips(Product product) {
        if (chipGroupSizes == null) return;
        chipGroupSizes.removeAllViews();

        if (product.getSizes() != null && !product.getSizes().isEmpty()) {
            String[] sizes = product.getSizes().split(",");
            for (int i = 0; i < sizes.length; i++) {
                String sizeStr = sizes[i].trim();
                Chip chip = new Chip(this);
                chip.setId(View.generateViewId());
                chip.setText(sizeStr);
                chip.setCheckable(true);
                chip.setClickable(true);
                chip.setShapeAppearanceModel(chip.getShapeAppearanceModel().toBuilder().setAllCornerSizes(dpToPx(20)).build());
                chip.setChipBackgroundColor(getColorStateList(R.color.chip_size_bg_color));
                chip.setChipStrokeColor(getColorStateList(R.color.chip_size_stroke_color));
                chip.setChipStrokeWidth(dpToPx(1));
                chip.setTextColor(getColorStateList(R.color.chip_size_text_color));
                chip.setEnsureMinTouchTargetSize(false);
                chipGroupSizes.addView(chip);

                if (i == 0) {
                    chip.setChecked(true);
                    selectedSize = sizeStr;
                }
            }
        }

        chipGroupSizes.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds != null && !checkedIds.isEmpty()) {
                Chip chip = group.findViewById(checkedIds.get(0));
                if (chip != null) selectedSize = chip.getText().toString();
            } else {
                selectedSize = "";
            }
            updateVariantStockDisplay();
        });
    }

    private void setupColorChips(Product product) {
        if (chipGroupColors == null) return;
        chipGroupColors.removeAllViews();

        if (product.getColors() != null && !product.getColors().isEmpty()) {
            String[] colors = product.getColors().split(",");
            for (int i = 0; i < colors.length; i++) {
                String colorStr = colors[i].trim();
                Chip chip = new Chip(this);
                chip.setId(View.generateViewId());
                chip.setText(colorStr);
                chip.setCheckable(true);
                chip.setClickable(true);
                chip.setShapeAppearanceModel(chip.getShapeAppearanceModel().toBuilder().setAllCornerSizes(dpToPx(20)).build());
                chip.setChipBackgroundColor(getColorStateList(R.color.chip_color_bg_color));
                chip.setChipStrokeColor(getColorStateList(R.color.chip_color_stroke_color));
                chip.setChipStrokeWidth(dpToPx(1));
                chip.setTextColor(getColorStateList(R.color.chip_color_text_color));
                chip.setEnsureMinTouchTargetSize(false);
                chipGroupColors.addView(chip);

                if (i == 0) {
                    chip.setChecked(true);
                    selectedColor = colorStr;
                }
            }
        }

        chipGroupColors.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds != null && !checkedIds.isEmpty()) {
                Chip chip = group.findViewById(checkedIds.get(0));
                if (chip != null) selectedColor = chip.getText().toString();
            } else {
                selectedColor = "";
            }
            updateVariantStockDisplay();
        });
    }

    private float dpToPx(int dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    private void addToCart(Runnable onSuccessRunnable) {
        if (selectedSize == null || selectedSize.trim().isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn size", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedColor == null || selectedColor.trim().isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn màu", Toast.LENGTH_SHORT).show();
            return;
        }
        int vStock = currentProduct != null ? currentProduct.getStockForVariant(selectedSize, selectedColor) : 0;
        if (currentProduct == null || vStock <= 0) {
            Toast.makeText(this, "Biến thể này đã hết hàng", Toast.LENGTH_SHORT).show();
            return;
        }

        int userId = SharedPrefManager.getInstance(this).getUserId();
        CartItem cartItem = new CartItem(userId, currentProduct.getId(), selectedSize, selectedColor, quantity);
        cartRepository.addToCart(cartItem, vStock, new CartRepository.OnCartActionCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    Snackbar.make(findViewById(android.R.id.content), "Đã thêm vào giỏ hàng!", Snackbar.LENGTH_SHORT).show();
                    if (onSuccessRunnable != null) {
                        onSuccessRunnable.run();
                    }
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_SHORT).show());
            }
        });
    }
}
