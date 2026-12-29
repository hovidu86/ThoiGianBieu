package com.thoigianbieu.kiemsoat;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Các báo thức dự phòng. Mọi việc đếm nằm ở nhịp Handler trong dịch vụ; báo
 * thức là thứ duy nhất sống sót khi hệ thống giết dịch vụ, nên mỗi mốc quan
 * trọng đều có một cái để dựng dịch vụ dậy.
 */
public class LenLich {

    public static final String VIEC = "viec";
    public static final String VIEC_NHIP = "nhip";
    public static final String VIEC_NQ_HET_HAN = "nq_het_han";
    public static final String VIEC_HET_NGHI = "het_nghi";
    public static final String VIEC_DAU_KHUNG = "dau_khung";

    private static final int MA_NHIP = 3000;
    private static final int MA_NQ_HET_HAN = 7000;
    private static final int MA_HET_NGHI = 7001;
    private static final int MA_DAU_KHUNG = 7002;

    /**
     * Nhịp tự hồi phục: dịch vụ chết vì bất cứ lý do gì thì chậm nhất nửa tiếng
     * sau tự sống lại. Báo thức không chính xác nên Android gộp với các lần
     * đánh thức sẵn có, gần như không tốn thêm pin.
     */
    private static final long CHU_KY_NHIP = 30L * 60 * 1000;

    /** Nhịp hồi phục và mốc đầu khung giờ. Gọi lại bao nhiêu lần cũng được. */
    public static void datNen(Context ctx, CauHinh ch) {
        AlarmManager am = am(ctx);
        if (am == null) return;
        long bayGio = System.currentTimeMillis();
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, bayGio + CHU_KY_NHIP, CHU_KY_NHIP,
                taoY(ctx, MA_NHIP, VIEC_NHIP));
        // Đang cầm máy dùng mà tới giờ bắt đầu khung thì không có tin nào khởi
        // động bộ đếm, phải có báo thức riêng.
        if (ch.nqTuGio().equals(ch.nqDenGio())) {
            am.cancel(taoY(ctx, MA_DAU_KHUNG, VIEC_DAU_KHUNG));
        } else {
            dat(am, taoY(ctx, MA_DAU_KHUNG, VIEC_DAU_KHUNG),
                    CauHinh.mocKeTiep(bayGio, ch.nqTuGio()));
        }
    }

    public static void datHetHan(Context ctx, long luc) {
        AlarmManager am = am(ctx);
        if (am != null) dat(am, taoY(ctx, MA_NQ_HET_HAN, VIEC_NQ_HET_HAN), luc);
    }

    public static void huyHetHan(Context ctx) {
        AlarmManager am = am(ctx);
        if (am != null) am.cancel(taoY(ctx, MA_NQ_HET_HAN, VIEC_NQ_HET_HAN));
    }

    public static void datHetNghi(Context ctx, long luc) {
        AlarmManager am = am(ctx);
        if (am != null) dat(am, taoY(ctx, MA_HET_NGHI, VIEC_HET_NGHI), luc);
    }

    public static void huyHetNghi(Context ctx) {
        AlarmManager am = am(ctx);
        if (am != null) am.cancel(taoY(ctx, MA_HET_NGHI, VIEC_HET_NGHI));
    }

    /** App tắt: không để lại báo thức nào. */
    public static void huyHet(Context ctx) {
        AlarmManager am = am(ctx);
        if (am == null) return;
        am.cancel(taoY(ctx, MA_NHIP, VIEC_NHIP));
        am.cancel(taoY(ctx, MA_DAU_KHUNG, VIEC_DAU_KHUNG));
        huyHetHan(ctx);
        huyHetNghi(ctx);
    }

    private static AlarmManager am(Context ctx) {
        return (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
    }

    private static void dat(AlarmManager am, PendingIntent pi, long luc) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, luc, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, luc, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, luc, pi);
        }
    }

    private static PendingIntent taoY(Context ctx, int ma, String viec) {
        Intent i = new Intent(ctx, BaoThucReceiver.class);
        i.setAction("tgb.bao_thuc." + ma);
        i.putExtra(VIEC, viec);
        return PendingIntent.getBroadcast(ctx, ma, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
