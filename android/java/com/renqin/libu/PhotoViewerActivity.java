package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.InputStream;

/** Full-screen pinch-zoom page photo viewer. */
public class PhotoViewerActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);
        getWindow().getDecorView().setSystemUiVisibility(0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        String page = getIntent().getStringExtra("page");
        String photo = getIntent().getStringExtra("photo");
        String title = getIntent().getStringExtra("title");
        String returnId = getIntent().getStringExtra("returnId");
        AppStore store = AppStore.get(this);
        boolean returnPhoto = returnId != null && !returnId.isEmpty();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        TouchImageView iv = new TouchImageView(this);
        iv.setBackgroundColor(0xFF000000);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(iv, ilp);
        if (returnPhoto) {
            Bitmap bmp = PhotoStore.decodeFilePreview(store.returnPhotoFile(returnId), 3000);
            if (bmp != null) iv.setImageBitmap(bmp);
            else showMissing(root, "回礼备注图片");
        } else {
            String ledgerId = getIntent().getStringExtra("ledgerId");
            if (ledgerId == null || ledgerId.isEmpty()) ledgerId = store.activeId;
            InputStream in = store.openPhoto(ledgerId, page, photo);
            if (in != null) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                try { in.close(); } catch (Exception ignored) {}
                if (bmp != null) iv.setImageBitmap(bmp);
                else showMissing(root, page);
            } else {
                showMissing(root, page);
            }
        }

        TextView close = Ui.tv(this, "‹ 返回", 16f, 0xFFFFFFFF, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        close.setBackground(Ui.roundRect(this, 0x77000000, 22, 0x33FFFFFF, 0.5f));
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        clp.setMargins(Ui.dp(this, 14), Ui.dp(this, 12), 0, 0);
        root.addView(close, clp);

        String t = (title != null && !title.isEmpty()) ? title : (returnPhoto ? "回礼备注图片" : (LedgerData.normalizePage(page) + " · 本页照片"));
        TextView tvTitle = Ui.tv(this, t, 14.5f, 0xFFFFFFFF, true);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        tvTitle.setBackground(Ui.roundRect(this, 0x66000000, 18, 0, 0));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tlp.setMargins(0, Ui.dp(this, 12), 0, 0);
        root.addView(tvTitle, tlp);

        TextView tip = Ui.tv(this, "双指缩放 · 拖动查看 · 双击放大", 12f, 0xCCFFFFFF, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        tip.setBackground(Ui.roundRect(this, 0x55000000, 14, 0, 0));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        plp.setMargins(0, 0, 0, Ui.dp(this, 18));
        root.addView(tip, plp);

        setContentView(root);
    }

    private void showMissing(FrameLayout root, String page) {
        boolean returnPhoto = "回礼备注图片".equals(page);
        TextView tv = Ui.tv(this, returnPhoto ? "此回礼记录暂无备注图片" : "此页暂无照片\n（可在账本页右上角「导入 → 图片识别」为该账本添加照片）", 15f, 0xFFAEAEB2, false);
        tv.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
        root.addView(tv, lp);
    }
}
