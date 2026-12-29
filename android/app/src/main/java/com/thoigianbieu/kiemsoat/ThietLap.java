package com.thoigianbieu.kiemsoat;

/**
 * Trọn bộ thiết lập dùng ngắt quãng, tách khỏi nơi lưu để so sánh được bản
 * đang chạy với bản người dùng vừa chỉnh. Không đụng tới Android: kiểm thử được.
 */
public class ThietLap {

    public static final int DUNG_TOI_DA = 180;
    public static final int NGHI_TOI_DA = 60;
    public static final int CANH_BAO_TOI_DA = 10;
    public static final int LUOT_TOI_DA = 10;
    /** Đếm ngược trước khi nghỉ: 10, 15, 20, 25, 30 giây. */
    public static final int DEM_IT_NHAT = 10;
    public static final int DEM_TOI_DA = 30;
    public static final int DEM_BUOC = 5;

    public boolean bat;
    public int phutDung = 15;
    public int phutNghi = 5;
    public int phutReset = 5;
    public int canhBao = 2;
    public int giayDem = 15;
    public String tuGio = "00:00";
    public String denGio = "00:00";
    public int luotThoat = 2;
    public boolean khongKhoaKhiGoi = true;
    public boolean dungNhac = true;
    public int cheDo = NgatQuang.CHE_DO_HOI_DAN;

    public ThietLap banSao() {
        ThietLap t = new ThietLap();
        t.bat = bat;
        t.phutDung = phutDung;
        t.phutNghi = phutNghi;
        t.phutReset = phutReset;
        t.canhBao = canhBao;
        t.giayDem = giayDem;
        t.tuGio = tuGio;
        t.denGio = denGio;
        t.luotThoat = luotThoat;
        t.khongKhoaKhiGoi = khongKhoaKhiGoi;
        t.dungNhac = dungNhac;
        t.cheDo = cheDo;
        return t;
    }

    public boolean giong(ThietLap k) {
        return bat == k.bat && phutDung == k.phutDung && phutNghi == k.phutNghi
                && phutReset == k.phutReset && canhBao == k.canhBao
                && giayDem == k.giayDem
                && cungKhung(k) && luotThoat == k.luotThoat
                && khongKhoaKhiGoi == k.khongKhoaKhiGoi && dungNhac == k.dungNhac
                && cheDo == k.cheDo;
    }

    /** Từ giờ trùng đến giờ nghĩa là áp dụng cả ngày. */
    public boolean caNgay() {
        return tuGio.equals(denGio);
    }

    private boolean cungKhung(ThietLap k) {
        if (caNgay() && k.caNgay()) return true;
        return tuGio.equals(k.tuGio) && denGio.equals(k.denGio);
    }

    /**
     * Chỉnh cho các số không mâu thuẫn nhau: cảnh báo phải nằm trong đợt dùng,
     * và tắt màn hình bao lâu thì đếm lại không được ngắn hơn quãng nghỉ bắt
     * buộc — nếu không thì tự tắt máy luôn lợi hơn là nghỉ.
     */
    public void chinhHopLe() {
        phutDung = kep(phutDung, 1, DUNG_TOI_DA);
        phutNghi = kep(phutNghi, 1, NGHI_TOI_DA);
        phutReset = kep(phutReset, phutNghi, Math.max(phutNghi, NGHI_TOI_DA));
        canhBao = kep(canhBao, 0, Math.min(CANH_BAO_TOI_DA, phutDung - 1));
        giayDem = kep(giayDem / DEM_BUOC * DEM_BUOC, DEM_IT_NHAT, DEM_TOI_DA);
        luotThoat = kep(luotThoat, 0, LUOT_TOI_DA);
    }

    private static int kep(int v, int nho, int lon) {
        return Math.max(nho, Math.min(lon, v));
    }

    /**
     * Đổi từ bản này sang {@code moi} có nới lỏng kỷ luật ở điểm nào không —
     * có thì phải gõ mật khẩu. Một điểm nới ra là đủ, không bù trừ với điểm
     * siết lại. App đang tắt thì chẳng có gì để nới.
     */
    public boolean noiLong(ThietLap moi) {
        if (!bat) return false;
        if (!moi.bat) return true;
        if (moi.phutDung > phutDung || moi.phutNghi < phutNghi) return true;
        if (moi.phutReset < phutReset || moi.luotThoat > luotThoat) return true;
        if (!cungKhung(moi) && !moi.caNgay()) return true;
        if (moi.khongKhoaKhiGoi && !khongKhoaKhiGoi) return true;
        // "Không bớt" là cách tính chặt nhất; hai cách kia mỗi cách lợi một kiểu.
        return moi.cheDo != cheDo && moi.cheDo != NgatQuang.CHE_DO_CU;
    }

    /**
     * Nấc tăng giảm của số phút dùng: dưới 5 thì từng phút, từ 5 trở lên thì
     * nhảy tới bội số 5 gần nhất.
     */
    public static int nacPhutDung(int hienTai, boolean tang) {
        int v;
        if (tang) v = hienTai < 5 ? hienTai + 1 : (hienTai / 5 + 1) * 5;
        else v = hienTai <= 5 ? hienTai - 1 : ((hienTai - 1) / 5) * 5;
        return kep(v, 1, DUNG_TOI_DA);
    }

    /** "3" cho 15/5, "3,8" cho 15/4 — không hiện "3,0". */
    public static String tiLe(int dung, int reset) {
        if (reset <= 0) return "?";
        if (dung % reset == 0) return String.valueOf(dung / reset);
        return String.format(java.util.Locale.US, "%.1f", dung / (double) reset).replace('.', ',');
    }
}
