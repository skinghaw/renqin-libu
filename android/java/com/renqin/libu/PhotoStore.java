package com.renqin.libu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Copies user-selected page photos into the ledger-private photo folder (local only). */
public class PhotoStore {
    private static final int MAX_EDGE = 2200;
    private static final int MAX_BYTES = 40 * 1024 * 1024;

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

    public static boolean deletePagePhoto(AppStore store, String ledgerId, String page) {
        if (store == null || ledgerId == null || page == null) return false;
        File f = store.photoFile(ledgerId, page);
        return f.exists() && f.delete();
    }
}