package com.example.apnaghar;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.exifinterface.media.ExifInterface;

final class SupabaseStorageUploader {
    private static final int MAX_IMAGE_DIMENSION = 1600;
    private static final int MAX_UPLOAD_BYTES = 1200 * 1024;
    interface Success { void onUploaded(String publicUrl); }
    interface Failure { void onFailed(String reason); }

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private SupabaseStorageUploader() { }

    static void upload(Context context, Uri imageUri, String projectUrl, String apiKey,
                       String bucket, String objectPath, Success success, Failure failure) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                ContentResolver resolver = appContext.getContentResolver();
                byte[] imageBytes = compressImage(resolver, imageUri);

                String encodedBucket = Uri.encode(bucket);
                String encodedPath = Uri.encode(objectPath, "/");
                String endpoint = projectUrl.replaceAll("/+$", "")
                        + "/storage/v1/object/" + encodedBucket + "/" + encodedPath;
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setDoOutput(true);
                // Supabase publishable keys are opaque API keys, not JWTs. Send only the apikey header.
                connection.setRequestProperty("apikey", apiKey);
                connection.setRequestProperty("Content-Type", "image/jpeg");
                connection.setRequestProperty("Cache-Control", "max-age=31536000");
                connection.setRequestProperty("x-upsert", "false");
                connection.setFixedLengthStreamingMode(imageBytes.length);

                try (java.io.OutputStream output = connection.getOutputStream()) {
                    output.write(imageBytes);
                }

                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) {
                    InputStream errorStream = connection.getErrorStream();
                    String detail = errorStream == null ? "HTTP " + status : readText(errorStream);
                    throw new IllegalStateException(detail.isEmpty() ? "HTTP " + status : detail);
                }
                String publicUrl = projectUrl.replaceAll("/+$", "")
                        + "/storage/v1/object/public/" + encodedBucket + "/" + encodedPath;
                MAIN.post(() -> success.onUploaded(publicUrl));
            } catch (Exception error) {
                String message = error.getMessage();
                if (message == null || message.trim().isEmpty()) message = "Check your network, bucket, and Storage policies.";
                final String failureMessage = message.length() > 240 ? message.substring(0, 240) : message;
                MAIN.post(() -> failure.onFailed(failureMessage));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static byte[] compressImage(ContentResolver resolver, Uri imageUri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = resolver.openInputStream(imageUri)) {
            if (input == null) throw new IllegalStateException("The selected photo could not be opened.");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IllegalStateException("This image format could not be read. Please choose a JPEG, PNG, or WebP photo.");
        }

        int sampleSize = 1;
        while (Math.max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_IMAGE_DIMENSION * 2) {
            sampleSize *= 2;
        }
        BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
        decodeOptions.inSampleSize = sampleSize;
        decodeOptions.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap decoded;
        try (InputStream input = resolver.openInputStream(imageUri)) {
            if (input == null) throw new IllegalStateException("The selected photo could not be opened.");
            decoded = BitmapFactory.decodeStream(input, null, decodeOptions);
        }
        if (decoded == null) throw new IllegalStateException("The selected photo could not be decoded.");

        Bitmap oriented = applyExifOrientation(resolver, imageUri, decoded);
        Bitmap scaled = scaleToLimit(oriented);
        if (scaled != oriented && oriented != decoded) oriented.recycle();
        if (scaled != decoded) decoded.recycle();

        try {
            int quality = 82;
            byte[] bytes = encodeJpeg(scaled, quality);
            while (bytes.length > MAX_UPLOAD_BYTES && quality > 58) {
                quality -= 8;
                bytes = encodeJpeg(scaled, quality);
            }
            return bytes;
        } finally {
            scaled.recycle();
        }
    }

    private static Bitmap applyExifOrientation(ContentResolver resolver, Uri imageUri, Bitmap bitmap) {
        try (InputStream input = resolver.openInputStream(imageUri)) {
            if (input == null) return bitmap;
            int orientation = new ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90: matrix.setRotate(90); break;
                case ExifInterface.ORIENTATION_ROTATE_180: matrix.setRotate(180); break;
                case ExifInterface.ORIENTATION_ROTATE_270: matrix.setRotate(270); break;
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.setScale(-1, 1); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.setScale(1, -1); break;
                case ExifInterface.ORIENTATION_TRANSPOSE:
                    matrix.setRotate(90); matrix.postScale(-1, 1); break;
                case ExifInterface.ORIENTATION_TRANSVERSE:
                    matrix.setRotate(270); matrix.postScale(-1, 1); break;
                default: return bitmap;
            }
            Bitmap transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (transformed != bitmap) bitmap.recycle();
            return transformed;
        } catch (Exception ignored) {
            return bitmap;
        }
    }

    private static Bitmap scaleToLimit(Bitmap bitmap) {
        int largest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (largest <= MAX_IMAGE_DIMENSION) return bitmap;
        float scale = (float) MAX_IMAGE_DIMENSION / largest;
        int width = Math.max(1, Math.round(bitmap.getWidth() * scale));
        int height = Math.max(1, Math.round(bitmap.getHeight() * scale));
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, width, height, true);
        if (resized != bitmap) bitmap.recycle();
        return resized;
    }

    private static byte[] encodeJpeg(Bitmap bitmap, int quality) throws Exception {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                throw new IllegalStateException("Could not compress this photo. Please choose another image.");
            }
            return output.toByteArray();
        }
    }

    private static String readText(InputStream input) throws Exception {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int count;
            while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString("UTF-8").trim();
        }
    }
}
