package com.example.shoestore.utils;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;

import com.bumptech.glide.Glide;
import com.example.shoestore.R;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class ImageUtils {
    private static final String TAG = "ImageUtils";

    public interface OnBillUploadCallback {
        void onSuccess(String billImageUrl);
        void onError(String errorMessage);
    }

    public static boolean isValidContextForGlide(Context context) {
        if (context == null) return false;
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            return !activity.isDestroyed() && !activity.isFinishing();
        }
        return true;
    }

    public static int getFallbackDrawableForProduct(String productName) {
        if (productName == null) return R.drawable.ic_shoe_nike;
        String lower = productName.toLowerCase();
        if (lower.contains("jordan")) {
            return R.drawable.ic_shoe_jordan;
        } else if (lower.contains("nike") || lower.contains("air force") || lower.contains("zoom")) {
            return R.drawable.ic_shoe_nike;
        } else if (lower.contains("adidas") || lower.contains("ultraboost") || lower.contains("stan smith") || lower.contains("nmd")) {
            return R.drawable.ic_shoe_adidas;
        } else if (lower.contains("puma") || lower.contains("suede") || lower.contains("rs-x") || lower.contains("cali")) {
            return R.drawable.ic_shoe_puma;
        } else if (lower.contains("converse") || lower.contains("chuck") || lower.contains("purcell") || lower.contains("star")) {
            return R.drawable.ic_shoe_converse;
        }
        return R.drawable.ic_shoe_default;
    }

    public static byte[] compressAndScaleImage(Context context, Uri imageUri, int maxDimension, int quality) throws Exception {
        InputStream input = context.getContentResolver().openInputStream(imageUri);
        if (input == null) throw new Exception("Không thể đọc tệp hình ảnh");

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(input, null, options);
        input.close();

        int origWidth = options.outWidth;
        int origHeight = options.outHeight;

        if (origWidth <= 0 || origHeight <= 0) {
            throw new Exception("Hình ảnh không hợp lệ");
        }

        int sampleSize = 1;
        while ((origWidth / sampleSize) > maxDimension * 2 || (origHeight / sampleSize) > maxDimension * 2) {
            sampleSize *= 2;
        }

        options.inJustDecodeBounds = false;
        options.inSampleSize = sampleSize;

        input = context.getContentResolver().openInputStream(imageUri);
        Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
        if (input != null) input.close();

        if (bitmap == null) throw new Exception("Lỗi giải mã hình ảnh");

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width > maxDimension || height > maxDimension) {
            float ratio = Math.min((float) maxDimension / width, (float) maxDimension / height);
            int newWidth = Math.round(width * ratio);
            int newHeight = Math.round(height * ratio);
            bitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        return baos.toByteArray();
    }

    public static String getFileNameFromUri(Context context, Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        result = cursor.getString(index);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (result == null) {
            result = uri.getPath();
            if (result != null) {
                int cut = result.lastIndexOf('/');
                if (cut != -1) {
                    result = result.substring(cut + 1);
                }
            }
        }
        return (result != null && !result.trim().isEmpty()) ? result : "bill_chuyen_khoan.jpg";
    }

    public static String getFileSizeDisplay(long sizeInBytes) {
        if (sizeInBytes <= 0) return "0 KB";
        if (sizeInBytes < 1024 * 1024) {
            return (sizeInBytes / 1024) + " KB";
        }
        return String.format(java.util.Locale.getDefault(), "%.1f MB", sizeInBytes / (1024.0 * 1024.0));
    }

    public static void uploadPaymentBill(Context context, int orderId, byte[] imageBytes, OnBillUploadCallback callback) {
        if (imageBytes == null || imageBytes.length == 0) {
            callback.onError("Vui lòng chọn ảnh bill chuyển khoản!");
            return;
        }

        String orderIdStr = String.valueOf(orderId);

        try {
            StorageReference ref = FirebaseStorage.getInstance().getReference("payment_bills/" + orderIdStr + ".jpg");
            ref.putBytes(imageBytes).addOnSuccessListener(taskSnapshot -> {
                ref.getDownloadUrl().addOnSuccessListener(downloadUri -> {
                    callback.onSuccess(downloadUri.toString());
                }).addOnFailureListener(e -> {
                    Log.w(TAG, "Storage download URL error, falling back to RTDB: " + e.getMessage());
                    fallbackUploadToRealtimeDatabase(orderIdStr, imageBytes, callback);
                });
            }).addOnFailureListener(e -> {
                Log.w(TAG, "Firebase Storage upload failed, falling back to RTDB: " + e.getMessage());
                fallbackUploadToRealtimeDatabase(orderIdStr, imageBytes, callback);
            });
        } catch (Exception e) {
            Log.w(TAG, "Firebase Storage exception, falling back to RTDB: " + e.getMessage());
            fallbackUploadToRealtimeDatabase(orderIdStr, imageBytes, callback);
        }
    }

    private static void fallbackUploadToRealtimeDatabase(String orderIdStr, byte[] imageBytes, OnBillUploadCallback callback) {
        try {
            String base64Image = "data:image/jpeg;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP);
            String nodePath = "payment_bills/" + orderIdStr;
            FirebaseDatabase.getInstance().getReference("payment_bills")
                    .child(orderIdStr)
                    .setValue(base64Image)
                    .addOnSuccessListener(aVoid -> {
                        callback.onSuccess("rtdb://" + nodePath);
                    })
                    .addOnFailureListener(e -> {
                        callback.onError("Lỗi tải ảnh bill: " + e.getMessage());
                    });
        } catch (Exception e) {
            callback.onError("Lỗi mã hóa ảnh: " + e.getMessage());
        }
    }

    public static void loadBillImage(Context context, String billUrl, ImageView imageView, ProgressBar progressBar) {
        if (!isValidContextForGlide(context) || imageView == null) return;

        if (billUrl == null || billUrl.trim().isEmpty()) {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            imageView.setImageDrawable(null);
            return;
        }

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        if (billUrl.startsWith("http://") || billUrl.startsWith("https://")) {
            Glide.with(context)
                    .load(billUrl)
                    .listener(new com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable>() {
                        @Override
                        public boolean onLoadFailed(com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                            if (progressBar != null) progressBar.setVisibility(View.GONE);
                            return false;
                        }

                        @Override
                        public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, com.bumptech.glide.load.DataSource dataSource, boolean isFirstResource) {
                            if (progressBar != null) progressBar.setVisibility(View.GONE);
                            return false;
                        }
                    })
                    .into(imageView);
        } else if (billUrl.startsWith("rtdb://") || billUrl.startsWith("payment_bills/")) {
            String path = billUrl.replace("rtdb://", "");
            FirebaseDatabase.getInstance().getReference(path).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    if (snapshot.exists()) {
                        String base64 = snapshot.getValue(String.class);
                        if (base64 != null && isValidContextForGlide(context)) {
                            decodeAndSetBase64(context, base64, imageView);
                        }
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                }
            });
        } else if (billUrl.startsWith("data:image")) {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            decodeAndSetBase64(context, billUrl, imageView);
        } else {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            Glide.with(context).load(billUrl).into(imageView);
        }
    }

    private static void decodeAndSetBase64(Context context, String base64Str, ImageView imageView) {
        if (!isValidContextForGlide(context) || imageView == null) return;
        try {
            String cleanBase64 = base64Str;
            if (cleanBase64.contains(",")) {
                cleanBase64 = cleanBase64.substring(cleanBase64.indexOf(",") + 1);
            }
            byte[] bytes = Base64.decode(cleanBase64, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bitmap != null && isValidContextForGlide(context)) {
                Glide.with(context).load(bitmap).into(imageView);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error decoding base64 image: " + e.getMessage());
        }
    }
}
