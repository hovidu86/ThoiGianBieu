package com.thoigianbieu.kiemsoat;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Giao diện duy nhất của app.
 *
 * Chỉnh là lưu, không có nút Lưu: các lần chạm liên tiếp được gộp lại rồi áp
 * dụng một lần ({@link #apDung}). Thay đổi nào nới lỏng giờ nghỉ thì phải gõ
 * mật khẩu, không gõ thì trả lại số cũ — nếu không, mở app tăng số phút là né
 * được mật khẩu thoát khẩn cấp.
 */
public class ChinhActivity extends Activity {

    /** Chờ chừng này sau lần chạm cuối mới áp dụng. */
    private static final long GOP_CHAM = 1500L;

    private static final int[][] MUC = {{15, 5}, {25, 5}, {45, 10}, {60, 15}};
    private static final int[] ID_MUC = {R.id.muc_1, R.id.muc_2, R.id.muc_3, R.id.muc_4};
    private static final int[] ID_CACH = {R.id.cach_0, R.id.cach_1, R.id.cach_2};
    private static final int[] ID_GIAO_DIEN = {R.id.gd_0, R.id.gd_1, R.id.gd_2};
    private static final int[] BIEU_TUONG =
            {R.drawable.tt_thuong, R.drawable.tt_sap, R.drawable.tt_nghi, R.drawable.tt_tat};
    /** Vừa đổi giao diện: màn hình dựng lại thì cuộn tới cuối, chỗ người dùng vừa bấm. */
    private static boolean vuaDoiGiaoDien;

    private final Handler tay = new Handler(Looper.getMainLooper());
    private final Runnable apDungSau = () -> apDung(true);

    private CauHinh ch;
    private NgatQuang nq;
    private MatKhau mk;

    /** Bản người dùng đang chỉnh, chưa chắc đã lưu. */
    private ThietLap nhap;
    /**
     * Hai số bị số khác ép theo (đếm lại không ngắn hơn nghỉ, cảnh báo phải nằm
     * trong đợt dùng). Giữ số người dùng thật sự chọn, để bấm nghỉ lên rồi
     * xuống lại thì chúng cũng về chỗ cũ.
     */
    private int resetMuon, canhBaoMuon;
    /** Đang tự đặt trạng thái công tắc, đừng coi là người dùng gạt. */
    private boolean dangVe;
    private Dialog hopDangMo;

    private int kieu;
    private SoLon soGio;
    private View khungThe;
    /** Khối màu đang tô màu của lúc tắt hay lúc chạy. null = chưa tô. */
    private Boolean khoiDangTat;
    private Switch ctBat, ctGoi, ctNhac;
    private TextView dongChinh, nhanGio, tkDung, tkNghi, tkLuot, cachNoi, ghiChuKhung, mkGhiChu;
    private Button nutTuGio, nutDenGio, nutMatKhau;
    private TangGiam tgDung, tgNghi, tgCanhBao, tgDem, tgLuot, tgReset;

    private final Runnable nhipVe = new Runnable() {
        @Override
        public void run() {
            veTrangThai();
            tay.postDelayed(this, 500);
        }
    };

    /* ==================== VÒNG ĐỜI ==================== */

    @Override
    protected void onCreate(Bundle luu) {
        ch = new CauHinh(this);
        kieu = ch.giaoDien();
        setTheme(KieuGiaoDien.THEME[kieu]);
        super.onCreate(luu);
        DonBanCu.chay(this);
        nq = new NgatQuang(ch);
        mk = new MatKhau(this);
        docLai();

        setContentView(KieuGiaoDien.MAN_CHINH[kieu]);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);   // bỏ dải xám mờ ở đáy
        }
        chuaCho();
        timVaGan();
        if (vuaDoiGiaoDien) {
            vuaDoiGiaoDien = false;
            ScrollView cuon = findViewById(R.id.cuon);
            cuon.post(() -> cuon.scrollTo(0, cuon.getChildAt(0).getHeight()));
        }

        DichVuKhoa.goi(this, DichVuKhoa.HANH_DONG_CANH_GIU);
        if (CapNhat.toiLucTuKiemTra(this)) tay.postDelayed(() -> kiemTraBanMoi(true), 1500);
    }

    @Override
    protected void onResume() {
        super.onResume();
        docLai();
        veHet();
        tay.post(nhipVe);
    }

    @Override
    protected void onPause() {
        tay.removeCallbacks(nhipVe);
        tay.removeCallbacks(apDungSau);
        // Rời app lúc chưa kịp áp dụng: siết chặt thì lưu, nới lỏng thì bỏ.
        apDung(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tay.removeCallbacksAndMessages(null);
        if (hopDangMo != null) hopDangMo.dismiss();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int ma, String[] quyen, int[] ket) {
        // Từ chối rồi thì Android không hỏi lại nữa, phải mở trang cài đặt.
        if (ket.length > 0 && ket[0] != PackageManager.PERMISSION_GRANTED
                && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    /** Chừa chỗ cho thanh hệ thống ở khung ngoài, để nội dung không cuộn chồng dưới đồng hồ. */
    private void chuaCho() {
        View goc = findViewById(R.id.goc), cuon = findViewById(R.id.cuon);
        View phai = findViewById(R.id.cot_phai), khoi = findViewById(R.id.khoi);
        if (phai == null) {
            GiaoDien.chuaChoThanhHeThong(goc, new View[]{goc}, new View[]{cuon});
        } else {
            // Khối màu hai cột: mảng màu tràn lên tận mép trên.
            GiaoDien.chuaChoThanhHeThong(goc, new View[]{khoi, phai}, new View[]{khoi, cuon});
        }
    }

    /* ==================== GẮN NÚT ==================== */

    private void timVaGan() {
        khungThe = findViewById(R.id.goc);
        soGio = findViewById(R.id.so_gio);
        nhanGio = findViewById(R.id.nhan_gio);
        ctBat = findViewById(R.id.ct_bat);
        ctGoi = findViewById(R.id.ct_goi);
        ctNhac = findViewById(R.id.ct_nhac);
        dongChinh = findViewById(R.id.dong_chinh);
        tkDung = findViewById(R.id.tk_dung);
        tkNghi = findViewById(R.id.tk_nghi);
        tkLuot = findViewById(R.id.tk_luot);
        cachNoi = findViewById(R.id.cach_noi);
        ghiChuKhung = findViewById(R.id.ghi_chu_khung);
        mkGhiChu = findViewById(R.id.mk_ghi_chu);
        nutTuGio = findViewById(R.id.nut_tu_gio);
        nutDenGio = findViewById(R.id.nut_den_gio);
        nutMatKhau = findViewById(R.id.nut_mat_khau);

        ctBat.setOnCheckedChangeListener((v, bat) -> { if (!dangVe) gatBat(bat); });
        ctGoi.setOnCheckedChangeListener((v, bat) -> {
            if (dangVe) return;
            nhap.khongKhoaKhiGoi = bat;
            daChinh();
        });
        ctNhac.setOnCheckedChangeListener((v, bat) -> {
            if (dangVe) return;
            nhap.dungNhac = bat;
            daChinh();
        });

        for (int i = 0; i < MUC.length; i++) {
            final int dung = MUC[i][0], nghi = MUC[i][1];
            Button b = findViewById(ID_MUC[i]);
            String d1 = getString(R.string.muc_dong_1, dung), d2 = getString(R.string.muc_dong_2, nghi);
            SpannableString s = new SpannableString(d1 + "\n" + d2);
            s.setSpan(new RelativeSizeSpan(0.86f), d1.length(), s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                s.setSpan(new TypefaceSpan(KieuGiaoDien.phong(this, R.attr.pVua)), d1.length(), s.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            b.setText(s);
            b.setContentDescription(getString(R.string.muc_doc, dung, nghi));
            if (kieu == KieuGiaoDien.MUC_NUOC) b.setBackground(new NutNuoc(this, dung / 66f));
            b.setOnClickListener(v -> {
                nhap.phutDung = dung;
                nhap.phutNghi = nghi;
                resetMuon = nghi;
                daChinh();
            });
        }
        for (int i = 0; i < ID_CACH.length; i++) {
            final int cach = i;   // trùng với NgatQuang.CHE_DO_*
            findViewById(ID_CACH[i]).setOnClickListener(v -> {
                nhap.cheDo = cach;
                daChinh();
            });
        }

        for (int i = 0; i < ID_GIAO_DIEN.length; i++) {
            final int k = i;
            findViewById(ID_GIAO_DIEN[i]).setOnClickListener(v -> doiGiaoDien(k));
        }
        // Khối màu: bấm chỗ nào trong ô cũng gạt được công tắc.
        View oGoi = findViewById(R.id.o_goi), oNhac = findViewById(R.id.o_nhac);
        if (oGoi != null) oGoi.setOnClickListener(v -> ctGoi.toggle());
        if (oNhac != null) oNhac.setOnClickListener(v -> ctNhac.toggle());

        tgDung = new TangGiam(findViewById(R.id.ts_dung), getString(R.string.dung), tang -> {
            nhap.phutDung = ThietLap.nacPhutDung(nhap.phutDung, tang);
            daChinh();
        });
        tgNghi = new TangGiam(findViewById(R.id.ts_nghi), getString(R.string.nghi), tang -> {
            nhap.phutNghi += tang ? 1 : -1;
            daChinh();
        });
        tgCanhBao = new TangGiam(findViewById(R.id.ts_canh_bao), getString(R.string.canh_bao_truoc), tang -> {
            canhBaoMuon = nhap.canhBao + (tang ? 1 : -1);
            daChinh();
        });
        tgDem = new TangGiam(findViewById(R.id.ts_dem), getString(R.string.dem_nguoc_cuoi), tang -> {
            nhap.giayDem += tang ? ThietLap.DEM_BUOC : -ThietLap.DEM_BUOC;
            daChinh();
        });
        tgLuot = new TangGiam(findViewById(R.id.ts_luot), getString(R.string.luot_moi_ngay), tang -> {
            nhap.luotThoat += tang ? 1 : -1;
            daChinh();
        });
        tgReset = new TangGiam(findViewById(R.id.ts_reset), getString(R.string.dem_lai_sau), tang -> {
            resetMuon = nhap.phutReset + (tang ? 1 : -1);
            daChinh();
        });

        nutTuGio.setOnClickListener(v -> GiaoDien.chonGio(this, nhap.tuGio, g -> {
            nhap.tuGio = g;
            daChinh();
        }));
        nutDenGio.setOnClickListener(v -> GiaoDien.chonGio(this, nhap.denGio, g -> {
            nhap.denGio = g;
            daChinh();
        }));
        nutMatKhau.setOnClickListener(v -> moDoiMatKhau());
        findViewById(R.id.nut_thong_tin).setOnClickListener(v -> moThongTin());
        findViewById(R.id.nut_cap_quyen).setOnClickListener(v -> xinLopPhu());
        findViewById(R.id.nut_bo_qua).setOnClickListener(v -> {
            ch.datBoQuaQuyenPhu();
            veBuoc();
        });
    }

    /* ==================== ÁP DỤNG THAY ĐỔI ==================== */

    private void docLai() {
        nhap = ch.doc();
        resetMuon = nhap.phutReset;
        canhBaoMuon = nhap.canhBao;
    }

    private void daChinh() {
        nhap.phutReset = resetMuon;
        nhap.canhBao = canhBaoMuon;
        nhap.chinhHopLe();
        veThietLap();
        tay.removeCallbacks(apDungSau);
        tay.postDelayed(apDungSau, GOP_CHAM);
    }

    /** @param hoiDuoc đang ở trong app nên hỏi mật khẩu được */
    private void apDung(boolean hoiDuoc) {
        final ThietLap cu = ch.doc();
        if (nhap.giong(cu)) return;
        // Hộp mật khẩu đang mở cho chính thay đổi này; đóng nó sẽ tự trả số cũ.
        // Hộp khác (đổi mật khẩu) thì đợi nó đóng rồi mới áp dụng.
        if (hopDangMo != null && hopDangMo.isShowing() && hoiDuoc) {
            tay.postDelayed(apDungSau, GOP_CHAM);
            return;
        }

        if (!cu.noiLong(nhap) || !mk.daDat()) {
            luu(nhap);
            return;
        }
        if (!hoiDuoc) {
            docLai();
            return;
        }
        final ThietLap moi = nhap.banSao();
        hoiMatKhau(getString(R.string.noi_long_phu), getString(R.string.nut_ap_dung), () -> luu(moi));
    }

    private void luu(ThietLap t) {
        ch.luu(t);
        nhap = t.banSao();
        // Dịch vụ đang chết thì không ai dọn báo thức khi tắt app.
        if (!t.bat) LenLich.huyHet(this);
        DichVuKhoa.goi(this, DichVuKhoa.HANH_DONG_DOI_THIET_LAP);
        veHet();
    }

    private void gatBat(boolean bat) {
        tay.removeCallbacks(apDungSau);
        if (bat) {
            if (!Settings.canDrawOverlays(this) || !mk.daDat()) {
                Toast.makeText(this, R.string.can_buoc, Toast.LENGTH_LONG).show();
                veHet();
                return;
            }
            nhap.bat = true;
            luu(nhap);
            return;
        }
        final ThietLap moi = ch.doc();
        moi.bat = false;
        if (mk.daDat()) hoiMatKhau(getString(R.string.tat_app_phu), getString(R.string.nut_tat), () -> luu(moi));
        else luu(moi);
    }

    private void doiGiaoDien(int moi) {
        if (moi == kieu) return;
        // Dựng lại màn hình là bỏ thay đổi chưa áp dụng, nên áp dụng trước đã.
        tay.removeCallbacks(apDungSau);
        apDung(true);
        if (hopDangMo != null && hopDangMo.isShowing()) return;
        ch.datGiaoDien(moi);
        NhatKy.ghi(this, "doi-giao-dien", String.valueOf(moi));
        vuaDoiGiaoDien = true;
        recreate();
    }

    /** Hỏi mật khẩu trước khi nới lỏng. Không gõ được thì mọi số trở về như cũ. */
    private void hoiMatKhau(String phu, String nut, Runnable khiDung) {
        View v = LayoutInflater.from(this).inflate(R.layout.hop_mat_khau, null);
        final Dialog d = moHop(v);
        final boolean[] xong = {false};
        HopMatKhau h = new HopMatKhau(v, getString(R.string.noi_long), phu, nut, () -> {
            xong[0] = true;
            d.dismiss();
            khiDung.run();
        }, d::dismiss);
        d.setOnDismissListener(x -> {
            hopDangMo = null;
            if (xong[0]) return;
            docLai();
            veHet();
        });
        h.moBanPhim();
    }

    /** Hộp thoại nền trong suốt, nội dung tự vẽ khung. */
    private Dialog moHop(View v) {
        if (hopDangMo != null) hopDangMo.dismiss();
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(v);
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        float mat = getResources().getDisplayMetrics().density;
        int rong = getResources().getDisplayMetrics().widthPixels;
        w.setLayout((int) Math.min(rong - 24 * mat, 420 * mat), ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        hopDangMo = d;
        d.show();
        return d;
    }

    /* ==================== VẼ ==================== */

    private void veHet() {
        veThietLap();
        veTrangThai();
        veBuoc();
        veMatKhau();
    }

    private void veThietLap() {
        dangVe = true;
        ctBat.setChecked(ch.ngatQuangBat());
        ctGoi.setChecked(nhap.khongKhoaKhiGoi);
        ctNhac.setChecked(nhap.dungNhac);
        dangVe = false;

        for (int i = 0; i < MUC.length; i++) {
            findViewById(ID_MUC[i]).setSelected(
                    nhap.phutDung == MUC[i][0] && nhap.phutNghi == MUC[i][1]);
        }
        for (int i = 0; i < ID_CACH.length; i++) findViewById(ID_CACH[i]).setSelected(nhap.cheDo == i);
        for (int i = 0; i < ID_GIAO_DIEN.length; i++) findViewById(ID_GIAO_DIEN[i]).setSelected(kieu == i);
        View oGoi = findViewById(R.id.o_goi), oNhac = findViewById(R.id.o_nhac);
        if (oGoi != null) oGoi.setActivated(nhap.khongKhoaKhiGoi);
        if (oNhac != null) oNhac.setActivated(nhap.dungNhac);

        String dung = getString(R.string.so_phut, nhap.phutDung);
        tgDung.hien(String.valueOf(nhap.phutDung), dung,
                nhap.phutDung > 1, nhap.phutDung < ThietLap.DUNG_TOI_DA);
        tgNghi.hien(String.valueOf(nhap.phutNghi), getString(R.string.so_phut, nhap.phutNghi),
                nhap.phutNghi > 1, nhap.phutNghi < ThietLap.NGHI_TOI_DA);
        String cb = nhap.canhBao == 0 ? getString(R.string.khong_canh_bao)
                : getString(R.string.so_phut, nhap.canhBao);
        tgCanhBao.hien(cb, cb, nhap.canhBao > 0,
                nhap.canhBao < Math.min(ThietLap.CANH_BAO_TOI_DA, nhap.phutDung - 1));
        String dem = getString(R.string.so_giay, nhap.giayDem);
        tgDem.hien(dem, dem, nhap.giayDem > ThietLap.DEM_IT_NHAT, nhap.giayDem < ThietLap.DEM_TOI_DA);
        String luot = getString(R.string.so_luot, nhap.luotThoat);
        tgLuot.hien(luot, luot, nhap.luotThoat > 0, nhap.luotThoat < ThietLap.LUOT_TOI_DA);
        String reset = getString(R.string.so_phut, nhap.phutReset);
        tgReset.hien(reset, reset, nhap.phutReset > nhap.phutNghi,
                nhap.phutReset < ThietLap.NGHI_TOI_DA);

        cachNoi.setText(nhap.cheDo == NgatQuang.CHE_DO_CU ? getString(R.string.cach_khong_bot_noi)
                : nhap.cheDo == NgatQuang.CHE_DO_TRU_NGHI ? getString(R.string.cach_bot_nghi_noi)
                : getString(R.string.cach_them_dung_noi, ThietLap.tiLe(nhap.phutDung, nhap.phutReset)));
        nutTuGio.setText(nhap.tuGio);
        nutTuGio.setContentDescription(getString(R.string.tu_gio) + " " + nhap.tuGio);
        nutDenGio.setText(nhap.denGio);
        nutDenGio.setContentDescription(getString(R.string.den_gio) + " " + nhap.denGio);
        ghiChuKhung.setVisibility(nhap.caNgay() ? View.VISIBLE : View.GONE);
    }

    /** Thẻ chính: đọc thẳng trạng thái đã lưu, dịch vụ đang chạy ghi vào đó. */
    private void veTrangThai() {
        long bayGio = System.currentTimeMillis();
        String so, nhan, dong;
        float phan = 0;
        int tt = HienGio.THUONG;

        if (!ch.ngatQuangBat()) {
            tt = HienGio.TAT;
            so = getString(R.string.phut_ngan, nhap.phutDung);
            nhan = getString(R.string.moi_dot);
            dong = getString(R.string.bat_de_bat_dau);
        } else if (nq.dangNghi(bayGio)) {
            long con = nq.conNghi(bayGio);
            so = CauHinh.phutGiay(con);
            nhan = getString(R.string.con_phai_nghi);
            dong = getString(R.string.dung_lai_luc, CauHinh.gioPhut(bayGio + con));
            phan = con / (float) Math.max(1, Math.max(con, ch.nqDoDaiNghi()));
            tt = HienGio.NGHI;
        } else if (!nq.dangApDung(bayGio)) {
            tt = HienGio.TAT;
            so = "—";
            nhan = getString(R.string.khong_dem);
            dong = getString(R.string.bat_dau_luc, ch.nqTuGio());
        } else {
            long con = Math.max(0, nq.conLai(bayGio));
            boolean sap = con <= Math.max(1, ch.nqCanhBaoPhut()) * 60_000L;
            so = CauHinh.phutGiay(con);
            nhan = getString(R.string.con_duoc_dung_nho);
            dong = sap ? getString(R.string.sap_nghi)
                    : getString(R.string.nghi_luc, CauHinh.gioPhut(bayGio + con));
            phan = con / (ch.nqPhutDung() * 60_000f);
            if (sap) tt = HienGio.SAP;
        }
        veGio(tt, phan, so, nhan);
        dat(dongChinh, dong);
        dat(tkDung, CauHinh.doDai(nq.tongHomNay(bayGio)));
        dat(tkNghi, String.valueOf(ch.nqSoDotHomNay()));
        dat(tkLuot, String.valueOf(nq.luotKhanCapConLai()));
        veMatKhau();
    }

    private void veGio(int tt, float phan, String so, String nhan) {
        soGio.dat(so);
        soGio.setContentDescription(nhan + " " + so);
        dat(nhanGio, nhan);
        LopPhu.datGio(khungThe, tt, phan);
        dongChinh.setTextColor(KieuGiaoDien.mau(this, tt == HienGio.SAP ? R.attr.cSap : R.attr.cTrenKhoi));
        ImageView hinh = findViewById(R.id.bieu_tuong);
        if (hinh != null) hinh.setImageResource(BIEU_TUONG[tt]);
        if (kieu == KieuGiaoDien.KHOI_MAU) veKhoiMau(tt == HienGio.TAT);
    }

    /** Khối màu: tắt thì cả mảng trên cùng nhạt đi. */
    private void veKhoiMau(boolean tat) {
        if (khoiDangTat != null && khoiDangTat == tat) return;
        khoiDangTat = tat;
        int nen = KieuGiaoDien.mau(this, tat ? R.attr.cKhoiTat : R.attr.cKhoi);
        int o = KieuGiaoDien.mau(this, tat ? R.attr.cKhoiOTat : R.attr.cKhoiO);
        findViewById(R.id.khoi).setBackgroundTintList(ColorStateList.valueOf(nen));
        // Một cột thì dải sau thanh trạng thái là nền gốc, phải cùng màu với mảng.
        if (findViewById(R.id.cot_phai) == null) khungThe.setBackgroundColor(nen);
        for (int id : new int[]{R.id.o_tk_dung, R.id.o_tk_nghi, R.id.o_tk_luot}) {
            findViewById(id).setBackgroundTintList(ColorStateList.valueOf(o));
        }
    }

    private static void dat(TextView v, String s) {
        if (!s.contentEquals(v.getText())) v.setText(s);
    }

    private void veMatKhau() {
        long bayGio = System.currentTimeMillis();
        dat(nutMatKhau, getString(mk.daDat() ? R.string.nut_doi : R.string.nut_dat));
        String ghi = null;
        if (!mk.daDat()) ghi = getString(R.string.mat_khau_chua);
        else if (mk.dangQuen()) {
            long cho = mk.conChoDatLai();
            ghi = cho > 0 ? getString(R.string.mat_khau_cho, CauHinh.gioPhut(bayGio + cho))
                    : getString(R.string.mat_khau_dat_lai);
        } else if (mk.laMaCu()) ghi = getString(R.string.mat_khau_cu);
        mkGhiChu.setVisibility(ghi == null ? View.GONE : View.VISIBLE);
        if (ghi != null) dat(mkGhiChu, ghi);
    }

    /* ==================== CÁC BƯỚC CHUẨN BỊ ==================== */

    private void veBuoc() {
        boolean lopPhu = Settings.canDrawOverlays(this);
        boolean canMatKhau = !mk.daDat();
        boolean bat = ch.ngatQuangBat();
        boolean matQuyen = bat && !lopPhu;
        findViewById(R.id.dai_mat_quyen).setVisibility(matQuyen ? View.VISIBLE : View.GONE);

        LinearLayout ds = findViewById(R.id.ds_buoc);
        ds.removeAllViews();
        int batBuoc = 0;
        if (!lopPhu && !matQuyen) {
            batBuoc++;
            themBuoc(ds, R.string.buoc_lop_phu, R.string.buoc_lop_phu_phu, R.string.nut_bat, this::xinLopPhu);
        }
        if (canMatKhau) {
            batBuoc++;
            themBuoc(ds, R.string.buoc_mat_khau, R.string.buoc_mat_khau_phu, R.string.nut_dat, this::moDoiMatKhau);
        }
        if (!ch.boQuaQuyenPhu() || batBuoc > 0) {
            if (!QuanTriReceiver.daBat(this)) {
                themBuoc(ds, R.string.buoc_tat_man, R.string.buoc_tat_man_phu, R.string.nut_bat, this::xinTatMan);
            }
            if (!coThongBao()) {
                themBuoc(ds, R.string.buoc_thong_bao, R.string.buoc_thong_bao_phu, R.string.nut_bat, this::xinThongBao);
            }
            if (!boGioiHanPin()) {
                themBuoc(ds, R.string.buoc_pin, R.string.buoc_pin_phu, R.string.nut_bat, this::xinPin);
            }
        }
        findViewById(R.id.the_buoc).setVisibility(ds.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        findViewById(R.id.nut_bo_qua).setVisibility(batBuoc == 0 ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.buoc_tieu_de)).setText(batBuoc > 0
                ? getString(R.string.buoc_con, batBuoc) : getString(R.string.buoc_nen));
    }

    private void themBuoc(LinearLayout ds, int ten, int phu, int nut, Runnable lam) {
        View v = LayoutInflater.from(this).inflate(R.layout.hang_buoc, ds, false);
        ((TextView) v.findViewById(R.id.buoc_ten)).setText(ten);
        ((TextView) v.findViewById(R.id.buoc_phu)).setText(phu);
        Button b = v.findViewById(R.id.buoc_nut);
        b.setText(nut);
        b.setContentDescription(getString(nut) + " " + getString(ten).toLowerCase());
        b.setOnClickListener(x -> lam.run());
        ds.addView(v);
    }

    private boolean coThongBao() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean boGioiHanPin() {
        return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }

    private void xinLopPhu() {
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
    }

    private void xinTatMan() {
        startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, QuanTriReceiver.thanhPhan(this))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.giai_thich_quan_tri)));
    }

    private void xinThongBao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private void xinPin() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    /* ==================== MẬT KHẨU ==================== */

    private void moDoiMatKhau() {
        final boolean quen = mk.dangQuen();
        final boolean datLaiDuoc = quen && mk.conChoDatLai() == 0;
        final boolean canCu = mk.daDat() && !datLaiDuoc;

        View v = LayoutInflater.from(this).inflate(R.layout.hop_doi_mat_khau, null);
        final EditText cu = v.findViewById(R.id.dmk_cu), moi = v.findViewById(R.id.dmk_moi),
                lai = v.findViewById(R.id.dmk_lai);
        final TextView loi = v.findViewById(R.id.dmk_loi);
        ((TextView) v.findViewById(R.id.dmk_tieu_de)).setText(
                mk.daDat() ? R.string.mk_doi_tieu_de : R.string.mk_dat_tieu_de);
        cu.setVisibility(canCu ? View.VISIBLE : View.GONE);

        final Dialog d = moHop(v);
        d.setOnDismissListener(x -> { hopDangMo = null; veHet(); });

        Button hien = v.findViewById(R.id.dmk_hien);
        hien.setOnClickListener(x -> {
            boolean che = moi.getTransformationMethod() != null;
            for (EditText o : new EditText[]{cu, moi, lai}) {
                int vt = o.getSelectionEnd();
                o.setTransformationMethod(che ? null
                        : android.text.method.PasswordTransformationMethod.getInstance());
                o.setSelection(Math.max(0, vt));
            }
            hien.setText(che ? R.string.mk_an : R.string.mk_hien);
        });

        Button nutQuen = v.findViewById(R.id.dmk_quen);
        nutQuen.setVisibility(mk.daDat() ? View.VISIBLE : View.GONE);
        nutQuen.setText(quen ? R.string.mk_huy_dat_lai : R.string.mk_quen);
        nutQuen.setOnClickListener(x -> {
            d.dismiss();
            if (quen) {
                mk.huyQuen();
                veMatKhau();
            } else {
                hoiQuen();
            }
        });

        final Runnable luu = () -> {
            int ma = 0;
            if (moi.length() < MatKhau.DAI_TOI_THIEU) ma = R.string.mk_ngan;
            else if (!moi.getText().toString().equals(lai.getText().toString())) ma = R.string.mk_khong_khop;
            if (ma == 0 && canCu) {
                if (!mk.thu(cu.getText().toString())) {
                    long cho = mk.conPhaiCho();
                    loi.setText(cho > 0 ? getString(R.string.mk_cho, (cho + 999) / 1000)
                            : getString(R.string.mk_cu_sai));
                    loi.setVisibility(View.VISIBLE);
                    return;
                }
            }
            if (ma != 0) {
                loi.setText(ma);
                loi.setVisibility(View.VISIBLE);
                return;
            }
            mk.dat(moi.getText().toString());
            NhatKy.ghi(this, "doi-mat-khau", datLaiDuoc ? "đặt lại sau khi quên" : "đã đổi");
            Toast.makeText(this, R.string.mk_da_luu, Toast.LENGTH_SHORT).show();
            d.dismiss();
        };
        v.findViewById(R.id.dmk_luu).setOnClickListener(x -> luu.run());
        v.findViewById(R.id.dmk_huy).setOnClickListener(x -> d.dismiss());
        lai.setOnEditorActionListener((o, viec, su) -> {
            if (viec != EditorInfo.IME_ACTION_DONE) return false;
            luu.run();
            return true;
        });
        (canCu ? cu : moi).requestFocus();
    }

    private void hoiQuen() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.mk_quen)
                .setMessage(R.string.mk_quen_noi)
                .setPositiveButton(R.string.mk_quen_bat_dau, (d, w) -> {
                    mk.batDauQuen();
                    NhatKy.ghi(this, "quen-mat-khau", "bắt đầu chờ 15 phút");
                    veMatKhau();
                })
                .setNegativeButton(R.string.mk_huy, null)
                .show();
    }

    /* ==================== THÔNG TIN VÀ CẬP NHẬT ==================== */

    private void moThongTin() {
        String noi = dong(R.string.tt_dich_vu, DichVuKhoa.dangChay, R.string.tt_chay, R.string.tt_khong_chay)
                + dong(R.string.buoc_lop_phu, Settings.canDrawOverlays(this), R.string.tt_co, R.string.tt_thieu)
                + dong(R.string.buoc_tat_man, QuanTriReceiver.daBat(this), R.string.tt_co, R.string.tt_thieu)
                + dong(R.string.buoc_thong_bao, coThongBao(), R.string.tt_co, R.string.tt_thieu)
                + dong(R.string.buoc_pin, boGioiHanPin(), R.string.tt_co, R.string.tt_thieu)
                + (ch.nqSoNeTranhHomNay() > 0
                ? "\n" + getString(R.string.tt_ne_tranh, ch.nqSoNeTranhHomNay()) + "\n" : "")
                + "\n" + getString(R.string.tt_phien_ban, CapNhat.tenPhienBanHienTai(this));
        new AlertDialog.Builder(this)
                .setTitle(R.string.ten_app)
                .setMessage(noi)
                .setPositiveButton(R.string.nut_dong, null)
                .setNeutralButton(R.string.nut_nhat_ky, (d, w) -> moNhatKy())
                .setNegativeButton(R.string.nut_kiem_tra, (d, w) -> kiemTraBanMoi(false))
                .show();
    }

    private String dong(int ten, boolean duoc, int co, int khong) {
        return getString(ten) + ": " + getString(duoc ? co : khong) + "\n";
    }

    private void moNhatKy() {
        String noi = NhatKy.docDeXem(this, 120);
        new AlertDialog.Builder(this)
                .setTitle(R.string.nut_nhat_ky)
                .setMessage(noi.isEmpty() ? getString(R.string.nhat_ky_trong) : noi)
                .setPositiveButton(R.string.nut_dong, null)
                .show();
    }

    private void kiemTraBanMoi(final boolean lang) {
        if (!lang) Toast.makeText(this, R.string.dang_kiem_tra, Toast.LENGTH_SHORT).show();
        CapNhat.kiemTra(this, new CapNhat.Xong() {
            @Override
            public void xong(CapNhat.BanMoi b) {
                if (isFinishing() || isDestroyed()) return;
                if (b != null) moBanMoi(b);
                else if (!lang) bao(getString(R.string.da_moi_nhat));
            }

            @Override
            public void hong(String loi) {
                if (!lang) bao(getString(R.string.loi_cap_nhat, loi));
            }
        });
    }

    private void moBanMoi(final CapNhat.BanMoi b) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.co_ban_moi, b.tenPhienBan))
                .setMessage(b.ghiChu)
                .setPositiveButton(R.string.nut_tai_cai, (d, w) -> {
                    bao(getString(R.string.dang_tai));
                    CapNhat.taiVaCai(this, b, null, new CapNhat.Xong() {
                        @Override public void xong(CapNhat.BanMoi x) { }
                        @Override public void hong(String loi) {
                            bao(getString(R.string.loi_cap_nhat, loi));
                        }
                    });
                })
                .setNegativeButton(R.string.de_sau, null)
                .show();
    }

    private void bao(String s) {
        Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show();
    }
}
