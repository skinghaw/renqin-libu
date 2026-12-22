package com.renqin.libu;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Tiny read-only ContentProvider for sharing exported xlsx files from cache/exports. */
public class LedgerFileProvider extends ContentProvider {
    public static final String AUTHORITY = "com.renqin.libu.files";

    private File resolve(Uri uri) throws FileNotFoundException {
        if (getContext() == null || uri == null) throw new FileNotFoundException("no context");
        String seg = uri.getLastPathSegment();
        if (seg == null) throw new FileNotFoundException("no file");
        if (seg.contains("/") || seg.contains("..")) throw new FileNotFoundException("invalid path");
        File exports = new File(getContext().getCacheDir(), "exports");
        File f = new File(exports, seg);
        try {
            if (!f.getCanonicalPath().startsWith(exports.getCanonicalPath() + File.separator)) throw new FileNotFoundException("invalid path");
        } catch (Exception e) { throw new FileNotFoundException("invalid path"); }
        if (!f.exists()) throw new FileNotFoundException("missing file");
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolve(uri);
            String[] cols = (projection == null || projection.length == 0)
                    ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
                    : projection;
            MatrixCursor c = new MatrixCursor(cols);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
                else row[i] = null;
            }
            c.addRow(row);
            return c;
        } catch (Exception e) { return null; }
    }

    @Override public String getType(Uri uri) {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
