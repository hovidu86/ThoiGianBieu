package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Thiết lập và trạng thái đang đếm, nằm trong SharedPreferences.
 * Tên tệp và tên khoá giữ nguyên từ các bản trước để cài đè không mất gì.
 */
public class CauHinh {

    public static final String TEP = "kiem_soat_may";

    private final SharedPreferences p;

    public CauHinh(Context ctx) {
        p = ctx.getApplicationContext().getSharedPreferences(TEP, Context.MODE_PRIVATE);
    }

    /* ==================== THIẾT LẬP ==================== */

    public boolean ngatQuangBat()     { return p.getBoolean("nqBat", false); }
    public int nqPhutDung()           { return p.getInt("nqPhutDung", 15); }
    public int nqPhutNghi()           { return p.getInt("nqPhutNghi", 5); }
    public int nqPhutReset()          { return p.getInt("nqPhutReset", 5); }
    public int nqCanhBaoPhut()        { return p.getInt("nqCanhBaoPhut", 2); }
    /** Đếm ngược bao nhiêu giây trước khi nghỉ. */
    public int nqGiayDem()            { return p.getInt("nqGiayDem", 15); }
    public String nqTuGio()           { return p.getString("nqTuGio", "00:00"); }
    public String nqDenGio()          { return p.getString("nqDenGio", "00:00"); }
    public int nqKhanCapMoiNgay()     { return p.getInt("nqKhanCapMoiNgay", 2); }
    public boolean nqKhongKhoaKhiGoi(){ return p.getBoolean("nqKhongKhoaKhiGoi", true); }
    public boolean chanAmThanhBat()   { return p.getBoolean("chanAmThanhBat", true); }
    /** Một trong ba hằng {@code NgatQuang.CHE_DO_*}. Mặc định là hồi dần. */
    public int nqCheDo()              { return p.getInt("nqCheDo", NgatQuang.CHE_DO_HOI_DAN); }

    public ThietLap doc() {
        ThietLap t = new ThietLap();
        t.bat = ngatQuangBat();
        t.phutDung = nqPhutDung();
        t.phutNghi = nqPhutNghi();
        t.phutReset = nqPhutReset();
        t.canhBao = nqCanhBaoPhut();
        t.giayDem = nqGiayDem();
        t.tuGio = nqTuGio();
        t.denGio = nqDenGio();
        t.luotThoat = nqKhanCapMoiNgay();
        t.khongKhoaKhiGoi = nqKhongKhoaKhiGoi();
        t.dungNhac = chanAmThanhBat();
        t.cheDo = nqCheDo();
        return t;
    }

    public void luu(ThietLap t) {
        p.edit()
                .putBoolean("nqBat", t.bat)
                .putInt("nqPhutDung", t.phutDung)
                .putInt("nqPhutNghi", t.phutNghi)
                .putInt("nqPhutReset", t.phutReset)
                .putInt("nqCanhBaoPhut", t.canhBao)
                .putInt("nqGiayDem", t.giayDem)
                .putString("nqTuGio", t.tuGio)
                .putString("nqDenGio", t.denGio)
                .putInt("nqKhanCapMoiNgay", t.luotThoat)
                .putBoolean("nqKhongKhoaKhiGoi", t.khongKhoaKhiGoi)
                .putBoolean("chanAmThanhBat", t.dungNhac)
                .putInt("nqCheDo", t.cheDo)
                .apply();
    }

    /** Một trong ba hằng của {@link KieuGiaoDien}. Mặc định là Mực nước. */
    public int giaoDien() {
        int k = p.getInt("giaoDien", KieuGiaoDien.MUC_NUOC);
        return k >= 0 && k < KieuGiaoDien.THEME.length ? k : KieuGiaoDien.MUC_NUOC;
    }
    public void datGiaoDien(int kieu) { p.edit().putInt("giaoDien", kieu).apply(); }

    /** Người dùng đã bấm bỏ qua lời nhắc bật các quyền không bắt buộc. */
    public boolean boQuaQuyenPhu()    { return p.getBoolean("boQuaQuyenPhu", false); }
    public void datBoQuaQuyenPhu()    { p.edit().putBoolean("boQuaQuyenPhu", true).apply(); }

    /* ==================== TRẠNG THÁI ĐỢT DÙNG ==================== */
    /* Phải sống sót qua việc dịch vụ bị hệ thống giết rồi dựng lại. */

    public long nqDaDungMs()      { return p.getLong("nqDaDungMs", 0L); }
    public long nqBatDauPhien()   { return p.getLong("nqBatDauPhien", 0L); }
    public long nqLucTatManHinh() { return p.getLong("nqLucTat", 0L); }
    public long nqKetThucNghi()   { return p.getLong("nqKetThucNghi", 0L); }

    public void nqDatTrangThai(long daDungMs, long batDauPhien, long lucTat) {
        p.edit()
                .putLong("nqDaDungMs", daDungMs)
                .putLong("nqBatDauPhien", batDauPhien)
                .putLong("nqLucTat", lucTat)
                .apply();
    }

    public void nqDatKetThucNghi(long luc) {
        p.edit().putLong("nqKetThucNghi", luc).apply();
    }

    /** Quãng nghỉ đang chạy dài bao nhiêu — để phát hiện đồng hồ bị vặn lùi. */
    public long nqDoDaiNghi()             { return p.getLong("nqDoDaiNghi", 0L); }
    public void nqDatDoDaiNghi(long ms)   { p.edit().putLong("nqDoDaiNghi", ms).apply(); }

    /** Quãng tắt màn hình dài nhất trong đợt hiện tại (chế độ trừ vào nghỉ). */
    public long nqNghiDaiNhat()           { return p.getLong("nqNghiDaiNhat", 0L); }
    public void nqDatNghiDaiNhat(long ms) { p.edit().putLong("nqNghiDaiNhat", ms).apply(); }

    /** Quãng nghỉ đang chạy đã được trừ bao nhiêu, để nói cho người dùng biết. */
    public long nqNghiDaTru()             { return p.getLong("nqNghiDaTru", 0L); }
    public void nqDatNghiDaTru(long ms)   { p.edit().putLong("nqNghiDaTru", ms).apply(); }

    /** Lúc thôi đếm vì tắt app hoặc hết khung giờ. 0 = không ở trạng thái đó. */
    public long nqLucNgung()              { return p.getLong("nqLucNgung", 0L); }
    public void nqDatLucNgung(long luc)   { p.edit().putLong("nqLucNgung", luc).apply(); }

    /** Vừa siết hạn mức xuống dưới mức đã dùng: được dùng nốt tới mốc này. */
    public long nqHanAn()                 { return p.getLong("nqHanAn", 0L); }
    public void nqDatHanAn(long luc)      { p.edit().putLong("nqHanAn", luc).apply(); }

    /* ==================== SỐ LIỆU TRONG NGÀY ==================== */

    private String homNay() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** Sang ngày mới thì xoá sạch số liệu hôm qua. */
    private void doiNgayNeuCan() {
        String nay = homNay();
        if (!nay.equals(p.getString("nqNgay", ""))) {
            p.edit().putString("nqNgay", nay)
                    .putLong("nqTongHomNay", 0L)
                    .putInt("nqSoDot", 0)
                    .putInt("nqSoKhanCap", 0)
                    .putInt("nqSoNeTranh", 0)
                    .apply();
        }
    }

    public long nqTongHomNay()     { doiNgayNeuCan(); return p.getLong("nqTongHomNay", 0L); }
    public int nqSoDotHomNay()     { doiNgayNeuCan(); return p.getInt("nqSoDot", 0); }
    public int nqSoKhanCapHomNay() { doiNgayNeuCan(); return p.getInt("nqSoKhanCap", 0); }
    public int nqSoNeTranhHomNay() { doiNgayNeuCan(); return p.getInt("nqSoNeTranh", 0); }

    public void nqCongThemHomNay(long ms) {
        if (ms <= 0) return;
        doiNgayNeuCan();
        p.edit().putLong("nqTongHomNay", p.getLong("nqTongHomNay", 0L) + ms).apply();
    }

    public void nqTangSoDot()     { tang("nqSoDot"); }
    public void nqTangSoKhanCap() { tang("nqSoKhanCap"); }
    public void nqTangSoNeTranh() { tang("nqSoNeTranh"); }

    private void tang(String khoa) {
        doiNgayNeuCan();
        p.edit().putInt(khoa, p.getInt(khoa, 0) + 1).apply();
    }

    /* ==================== MỐC THỜI GIAN ==================== */

    /** Trả về mốc HH:mm của đúng cái ngày mà {@code goc} rơi vào. */
    public static long mocTrongNgay(long goc, String hhmm) {
        String[] pp = hhmm.split(":");
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(goc);
        c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(pp[0]));
        c.set(Calendar.MINUTE, Integer.parseInt(pp[1]));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * Thời điểm {@code luc} có nằm trong khoảng {@code tu} -> {@code den} không.
     * Khoảng có thể vắt qua nửa đêm. Hai mốc bằng nhau nghĩa là cả ngày.
     */
    public static boolean trongKhoang(long luc, String tu, String den) {
        long batDau = mocTrongNgay(luc, tu);
        long ketThuc = mocTrongNgay(luc, den);
        if (batDau == ketThuc) return true;
        if (ketThuc < batDau) return luc >= batDau || luc < ketThuc;
        return luc >= batDau && luc < ketThuc;
    }

    /** Lần kế tiếp đồng hồ chỉ {@code hhmm}, tính từ sau {@code luc}. */
    public static long mocKeTiep(long luc, String hhmm) {
        long moc = mocTrongNgay(luc, hhmm);
        if (moc > luc) return moc;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(moc);
        c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    public boolean nqTrongKhungGio(long luc) {
        return trongKhoang(luc, nqTuGio(), nqDenGio());
    }

    /* ==================== CÁCH HIỆN SỐ ==================== */

    public static String hai(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    /** "14:32" */
    public static String gioPhut(long luc) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(luc));
    }

    /** "4:32", làm tròn lên để giây cuối cùng còn thấy số 1. */
    public static String phutGiay(long ms) {
        long giay = Math.max(0, (ms + 999) / 1000);
        return (giay / 60) + ":" + hai((int) (giay % 60));
    }

    /** "42 phút", "1 giờ 23". */
    public static String doDai(long ms) {
        long phut = ms / 60_000L;
        if (phut < 60) return phut + " phút";
        return (phut / 60) + " giờ " + hai((int) (phut % 60));
    }

    /** Kể cả giây lẻ, cho những quãng vài phút. */
    public static String doDaiGiay(long ms) {
        long giay = ms / 1000L;
        if (giay < 60) return giay + " giây";
        if (giay % 60 == 0) return (giay / 60) + " phút";
        return (giay / 60) + " phút " + (giay % 60) + " giây";
    }
}
