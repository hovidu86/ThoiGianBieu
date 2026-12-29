package com.thoigianbieu.kiemsoat;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.io.File;

/**
 * Dọn một lần khi nâng từ bản 3.x lên 4.0: khoá đêm và giấc ngủ đã bỏ, nhưng
 * báo thức, thông báo và dữ liệu của chúng còn nằm lại trên máy.
 *
 * Người dùng đã chọn xoá hẳn dữ liệu giấc ngủ (2026-12-29). Không đụng tới
 * thiết lập ngắt quãng, mật khẩu, và nhật ký.
 */
public class DonBanCu {

    private static final String CO = "daDonV4";

    public static void chay(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(CauHinh.TEP, Context.MODE_PRIVATE);
        if (p.getBoolean(CO, false)) return;

        String goi = ctx.getPackageName();
        String baoThuc = goi + ".BaoThucReceiver", nhacNgu = goi + ".NhacNguReceiver";
        huy(ctx, baoThuc, "tgb.bao_thuc.", 1000);
        huy(ctx, baoThuc, "tgb.bao_thuc.", 4000);
        // Mốc cảnh báo khoá đêm: mã = 2000 + số phút, danh sách nằm trong prefs
        // nên phải đọc trước khi xoá khoá đó.
        for (String s : p.getString("canhBaoDaDat", "").split(",")) {
            try {
                huy(ctx, baoThuc, "tgb.bao_thuc.", 2000 + Integer.parseInt(s.trim()));
            } catch (NumberFormatException ignore) { }
        }
        for (int ma = 5000; ma <= 5002; ma++) huy(ctx, nhacNgu, "tgb.nhac.", ma);

        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null) {
            for (int id : new int[]{2, 11, 12, 13}) nm.cancel(id);
            nm.deleteNotificationChannel("nhac_ngu");
        }

        for (String ten : new String[]{"cai-dat-ngu.json", "dem-ngu.json", "dem-nay.json"}) {
            File f = new File(ctx.getFilesDir(), ten);
            if (f.exists() && !f.delete()) NhatKy.ghi(ctx, "don-ban-cu", "không xoá được " + ten);
        }
        ctx.deleteSharedPreferences("phien_dung");

        p.edit()
                .remove("gioKhoa").remove("gioKetThuc").remove("lapLaiPhut")
                .remove("khoangCachGiay").remove("canhBaoPhut").remove("canhBaoDaDat")
                .remove("mocKhoa").remove("khoaTheoGioBat")
                .putBoolean(CO, true)
                .apply();
        NhatKy.ghi(ctx, "don-ban-cu", "đã bỏ khoá đêm và dữ liệu giấc ngủ");
    }

    /** Lớp nhận có thể đã bị xoá khỏi app nên gọi bằng tên. */
    private static void huy(Context ctx, String lop, String dauHanhDong, int ma) {
        Intent i = new Intent(dauHanhDong + ma);
        i.setComponent(new ComponentName(ctx.getPackageName(), lop));
        PendingIntent pi = PendingIntent.getBroadcast(ctx, ma, i,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi == null) return;
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(pi);
        pi.cancel();
    }
}
