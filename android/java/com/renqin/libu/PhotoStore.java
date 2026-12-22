package com.renqin.libu;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Copies user-selected page photos into the ledger-private photo folder (local only). */
public class PhotoStore {
    private static final int MAX_EDGE = 2200;
    private static final int MAX_RETURN_EDGE = 1800;
    private static final int MAX_BYTES = 40 * 1024 * 1024;

    /** Direct gallery/album picker for local images; the picker grants temporary read access, no storage permission needed. */
    public static Intent galleryImagePickIntent() {
        Intent pick = new Intent(Intent.ACTION_PICK);
        pick.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        pick.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        return pick;
    }

    /** Fallback when no gallery app handles ACTION_PICK. */
    public static Intent fallbackImagePickIntent() {
        Intent get = new Intent(Intent.ACTION_GET_CONTENT);
        get.addCategory(Intent.CATEGORY_OPENABLE);
        get.setType("image/*");
        get.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(get, "从图库选择图片");
    }

    public static byte[] readBytes(InputStream in) {
        if (in == null) return null;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_BYTES) return null;
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean savePagePhoto(Context ctx, AppStore store, String ledgerId, String page, Uri uri) {
        if (ctx == null || store == null || ledgerId == null || page == null || uri == null) return false;
        InputStream in = null;
        try {
            in = ctx.getContentResolver().openInputStream(uri);
            byte[] data = readBytes(in);
            if (data == null || data.length == 0) return false;
            return savePagePhotoBytes(ctx, store, ledgerId, page, data);
        } catch (Exception e) {
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    /** Decodes, rotates, compresses and saves one photo for the given ledger page. */
    public static boolean savePagePhotoBytes(Context ctx, AppStore store, String ledgerId, String page, byte[] data) {
        if (ctx == null || store == null || ledgerId == null || page == null || data == null || data.length == 0) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > MAX_EDGE) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            if (bmp == null) return false;

            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                ExifInterface ei = new ExifInterface(new ByteArrayInputStream(data));
                orientation = ei.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Exception ignored) {}

            Matrix matrix = new Matrix();
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270);
            if (!matrix.isIdentity()) {
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), matrix, true);
                if (rotated != bmp) bmp.recycle();
                bmp = rotated;
            }

            File dir = store.photoDir(ledgerId);
            if (!dir.exists() && !dir.mkdirs()) { bmp.recycle(); return false; }
            File dst = store.photoFile(ledgerId, page);
            File tmp = new File(dir, LedgerData.normalizePage(page) + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            boolean ok = bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.close();
            bmp.recycle();
            if (!ok) { tmp.delete(); return false; }
            if (dst.exists()) dst.delete();
            return tmp.renameTo(dst);
        } catch (Exception e) {
            return false;
        }
    }

    /** Copies a user-selected image for a standalone return-gift record's note (local only). */
    public static boolean saveReturnPhoto(Context ctx, AppStore store, String returnId, Uri uri) {
        if (ctx == null || store == null || returnId == null || returnId.isEmpty() || uri == null) return false;
        InputStream in = null;
        try {
            in = ctx.getContentResolver().openInputStream(uri);
            byte[] data = readBytes(in);
            if (data == null || data.length == 0) return false;
            return saveReturnPhotoBytes(store, returnId, data);
        } catch (Exception e) {
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    public static boolean saveReturnPhotoBytes(AppStore store, String returnId, byte[] data) {
        if (store == null || returnId == null || returnId.isEmpty() || data == null || data.length == 0) return false;
        Bitmap bmp = decodeRotated(data, MAX_RETURN_EDGE);
        if (bmp == null) return false;
        try {
            File dir = store.returnPhotoDir();
            if (!dir.exists() && !dir.mkdirs()) { bmp.recycle(); return false; }
            File dst = store.returnPhotoFile(returnId);
            File tmp = new File(dir, dst.getName() + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            boolean ok = bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.close();
            bmp.recycle();
            if (!ok) { tmp.delete(); return false; }
            if (dst.exists()) dst.delete();
            return tmp.renameTo(dst);
        } catch (Exception e) {
            try { bmp.recycle(); } catch (Exception ignored) {}
            return false;
        }
    }

    private static Bitmap decodeRotated(byte[] data, int maxEdge) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > maxEdge) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            if (bmp == null) return null;

            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                ExifInterface ei = new ExifInterface(new ByteArrayInputStream(data));
                orientation = ei.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Exception ignored) {}

            Matrix matrix = new Matrix();
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270);
            if (!matrix.isIdentity()) {
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), matrix, true);
                if (rotated != bmp) bmp.recycle();
                bmp = rotated;
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    /** Decodes a local image file as a downscaled preview (for thumbnails and dialogs). */
    public static Bitmap decodeFilePreview(File file, int maxEdge) {
        if (file == null || !file.exists()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > maxEdge) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    /** Decodes a content URI as a downscaled preview without keeping any permission. */
    public static Bitmap decodeUriPreview(Context ctx, Uri uri, int maxEdge) {
        if (ctx == null || uri == null) return null;
        InputStream in = null;
        try {
            in = ctx.getContentResolver().openInputStream(uri);
            byte[] data = readBytes(in);
            if (data == null || data.length == 0) return null;
            return decodeRotated(data, maxEdge);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    public static boolean deletePagePhoto(AppStore store, String ledgerId, String page) {
        if (store == null || ledgerId == null || page == null) return false;
        File f = store.photoFile(ledgerId, page);
        return f.exists() && f.delete();
    }
}