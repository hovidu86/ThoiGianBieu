package com.thoigianbieu.kiemsoat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Dựng cả ba giao diện ở nhiều cỡ màn hình rồi lưu ảnh vào thư mục riêng của app:
 * adb shell am start -n com.thoigianbieu.kiemsoat.thu/com.thoigianbieu.kiemsoat.ThuGiaoDien
 * Chạy xong ghi "XONG" vào logcat, nhãn ThuGiaoDien.
 */
public class ThuGiaoDien extends ChinhActivity {

    /** Rộng dp, cao dp, cỡ chữ phần trăm. */
    private static final int[][] CO = {
            {320, 748, 100}, {344, 840, 100}, {360, 800, 100}, {369, 905, 100}, {411, 914, 100},
            {673, 841, 100}, {800, 890, 100}, {800, 1280, 100}, {1280, 800, 100}, {914, 411, 100},
            {369, 905, 130}, {800, 890, 130}};
    private static final int DPI = 240;

    private static int thu;
    private static int kieuThu;
    private static boolean toi;
    private static int trangThai;

    private int[] co() {
        return CO[Math.min(thu, CO.length - 1)];
    }

    private static Configuration cauHinh(Context goc, int[] co, boolean toi) {
        Configuration c = new Configuration(goc.getResources().getConfiguration());
        c.screenWidthDp = co[0];
        c.screenHeightDp = co[1];
        c.smallestScreenWidthDp = Math.min(co[0], co[1]);
        c.orientation = co[0] > co[1] ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
        c.densityDpi = DPI;
        c.fontScale = co[2] / 100f;
        c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (toi ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return c;
    }

    @Override
    protected void attachBaseContext(Context goc) {
        super.attachBaseContext(goc);
        applyOverrideConfiguration(cauHinh(goc, co(), toi));
    }

    @Override
    protected void onCreate(Bundle luu) {
        CauHinh ch = new CauHinh(this);
        ch.datGiaoDien(kieuThu);
        ThietLap t = new ThietLap();
        t.bat = trangThai != HienGio.TAT;
        if (trangThai == 5) t.phutDung = 180;
        ch.luu(t);
        long bayGio = System.currentTimeMillis();
        long daDung = trangThai == HienGio.SAP ? 800_000 : 336_000;
        ch.nqDatTrangThai(daDung, 0, bayGio);
        ch.nqDatKetThucNghi(trangThai == HienGio.NGHI ? bayGio + 252_000 : 0);
        ch.nqDatDoDaiNghi(300_000);
        super.onCreate(luu);
        new Handler(Looper.getMainLooper()).postDelayed(this::chup, 250);
    }

    private void chup() {
        int[] co = co();
        String ten = "ABC".charAt(kieuThu) + "-" + co[0] + "x" + co[1] + (co[2] == 100 ? "" : "-chu" + co[2])
                + (toi ? "-toi" : "") + (trangThai == 0 ? "" : "-tt" + trangThai);
        try {
            if (trangThai != 4) {   // 4: để nguyên thẻ các bước chuẩn bị
                findViewById(R.id.the_buoc).setVisibility(View.GONE);
                findViewById(R.id.dai_mat_quyen).setVisibility(View.GONE);
            }
            View goc = findViewById(R.id.goc);
            goc.setPadding(0, goc.getPaddingTop() > 0 ? dp(24) : 0, 0, 0);
            View phai = findViewById(R.id.cot_phai), khoi = findViewById(R.id.khoi);
            if (phai != null) {
                phai.setPadding(0, dp(24), 0, 0);
                khoi.setPadding(khoi.getPaddingLeft(), dp(24), khoi.getPaddingRight(), khoi.getPaddingBottom());
            }
            // Cao hơn màn để thấy trọn phần cuộn.
            View cuon = ((ViewGroup) findViewById(R.id.cuon)).getChildAt(0);
            int w = dp(co[0]);
            goc.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(dp(co[1]), View.MeasureSpec.EXACTLY));
            int h = Math.max(dp(co[1]), cuon.getMeasuredHeight() + dp(34));
            luu(goc, w, h, "chinh-" + ten);

            if (trangThai == 0) {
                Context c = createConfigurationContext(cauHinh(this, co, toi));
                popup(LopPhu.canhBao(c, kieuThu, getString(R.string.cb_tieu_de, 2),
                        getString(R.string.cb_noi, 5), 0.13f), false, co, "canhbao-" + ten);
                View d = LopPhu.demNguoc(c, kieuThu, 15);
                LopPhu.veDemNguoc(d, 12, 15);
                popup(d, true, co, "demnguoc-" + ten);
                KhungPhu k = new KhungPhu(KieuGiaoDien.boc(c, kieuThu), () -> { });
                LopPhu.nghi(k, kieuThu, getString(R.string.loi_nhac));
                LopPhu.veNghi(k, 0.84f, thu % 2 == 0 ? "4:12" : "12:36", getString(R.string.dung_lai_luc, "14:36"));
                LopPhu.datNutThoat(k.findViewById(R.id.nut_thoat));
                luu(k, w, dp(co[1]), "nghi-" + ten);
            }
        } catch (Exception e) {
            Log.e("ThuGiaoDien", ten, e);
        }
        tiep();
    }

    private void popup(View v, boolean khoa, int[] co, String ten) throws Exception {
        Button b = v.findViewById(R.id.nut_thoat);
        if (khoa) LopPhu.khoaNutThoat(b);
        else LopPhu.datNutThoat(b);
        int w = Math.min(dp(co[0]), dp(440));
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        v.setBackgroundColor(0xFFD9DBDE);
        luu(v, w, v.getMeasuredHeight(), ten);
    }

    private void luu(View v, int w, int h, String ten) throws Exception {
        for (int i = 0; i < 2; i++) {
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, w, h);
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.MAGENTA);   // chỗ nào không được vẽ thì lộ ra ngay
        v.draw(c);
        try (FileOutputStream f = new FileOutputStream(new File(getExternalFilesDir(null), ten + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, f);
        }
        tran(v, ten);
    }

    /** Ghi ra logcat những dòng chữ bị cắt. */
    private static void tran(View v, String ten) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof android.widget.TextView) {
            android.widget.TextView t = (android.widget.TextView) v;
            android.text.Layout l = t.getLayout();
            if (l != null && t.length() > 0 && l.getHeight() > t.getHeight()
                    - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom() + 2) {
                Log.w("ThuGiaoDien", "CAT " + ten + ": " + t.getText().toString().replace('\n', '/'));
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) tran(g.getChildAt(i), ten);
        }
    }

    /** Lần lượt: mọi cỡ, rồi các trạng thái và bản tối ở hai cỡ chính. */
    private void tiep() {
        if (++kieuThu > 2) {
            kieuThu = 0;
            do thu++; while (thu < CO.length && trangThai + (toi ? 1 : 0) > 0 && CO[thu][0] != 369 && CO[thu][0] != 800);
        }
        if (thu >= CO.length || (trangThai + (toi ? 1 : 0) > 0 && thu > 6)) {
            if (toi) {
                thu = 0;
                toi = false;
                trangThai = 0;
                Log.i("ThuGiaoDien", "XONG");
                finish();
                return;
            }
            thu = 3;
            if (++trangThai > 5) {
                trangThai = 0;
                toi = true;
            }
        }
        startActivity(new Intent(this, ThuGiaoDien.class));
        overridePendingTransition(0, 0);
        finish();
    }

    private int dp(int v) {
        return Math.round(v * DPI / 160f);
    }
}
