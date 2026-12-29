package com.thoigianbieu.kiemsoat;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Dịch vụ nền của "Dùng ngắt quãng": đếm thời gian màn hình bật và máy đã mở
 * khoá, hết hạn mức thì cảnh báo, đếm ngược rồi bắt nghỉ.
 *
 * Vì sao dùng lớp phủ chứ không dùng Activity: từ Android 10, app chạy nền
 * không được tự mở Activity. Lớp phủ thì dựng lúc nào cũng được, lại nằm đè lên
 * cả màn hình chính nên bấm Home cũng không thoát.
 *
 * Diễn biến một đợt: đếm → popup cảnh báo → đếm ngược → nghỉ. Cả ba chỗ
 * sau đều có nút thoát khẩn cấp, mở cùng một ô mật khẩu ({@link #moMatKhau}).
 * Mọi thứ chạy trên luồng chính nên không có tranh chấp, chỉ cần để ý thứ tự.
 */
public class DichVuKhoa extends Service {

    public static final String HANH_DONG_CANH_GIU = "canh_giu";
    public static final String HANH_DONG_DOI_THIET_LAP = "doi_thiet_lap";
    private static final String HANH_DONG_THONG_BAO_BI_VUOT = "thong_bao_bi_vuot";

    /** Để màn hình chính biết dịch vụ còn sống hay không. */
    public static volatile boolean dangChay;

    /** Kênh mức MIN; Android khoá cứng cấu hình kênh sau lần tạo đầu tiên. */
    private static final String KENH_NEN = "chay_nen_min";
    private static final String KENH_CANH_BAO = "canh_bao";
    private static final int ID_NEN = 1;
    private static final int ID_NGAT_QUANG = 3;
    private static final int ID_MAT_QUYEN = 4;

    /**
     * Nhịp soát hạn mức: dày khi sắp hết đợt, thưa khi còn xa. Màn hình tắt là
     * ngừng hẳn, không có nhịp nào chạy.
     */
    private static final long SOAT_DAY = 10_000L;
    private static final long SOAT_THUA = 90_000L;
    /** Dải cảnh báo tự ẩn sau chừng này. */
    private static final long HIEN_CANH_BAO = 12_000L;
    /** Mở ô mật khẩu mà không gõ gì chừng này thì tự đóng. */
    private static final long CHO_GO = 30_000L;
    /** Nút vừa hiện ra dưới ngón tay đang chạm thì bỏ qua cú chạm đó. */
    private static final long BO_QUA_CHAM = 600L;
    /** Hoãn nghỉ vì gọi qua ứng dụng lâu nhất chừng này. Gọi di động thì không giới hạn. */
    private static final long HOAN_TOI_DA = 20 * 60_000L;
    /** Mất quyền lớp phủ giữa quãng nghỉ: tắt màn hình thưa thôi, để còn kịp cấp lại. */
    private static final long GIAN_CACH_TAT_BU = 30_000L;

    private CauHinh ch;
    private NgatQuang nq;
    private MatKhau mk;
    private WindowManager wm;
    private final Handler tay = new Handler(Looper.getMainLooper());

    private View lopCanhBao, lopDemNguoc, lopNghi, lopMatKhau;
    private HopMatKhau hopMatKhau;

    private Runnable nhip, nhipDemNguoc, nhipNghi, nhipMatKhau;
    private Runnable canhGacNghi, canhGacMoKhoa;
    private final Runnable tuAnCanhBao = this::goLopCanhBao;
    private final Runnable hetGioGo = () -> dongMatKhau(true);

    private boolean daCanhBaoDot;
    /** Mốc đếm ngược chạm 0 thì vào nghỉ. 0 = chưa đếm ngược. */
    private long demToi;
    /** Đã vào nghỉ lúc ô mật khẩu đang mở nên chưa tắt màn hình. */
    private boolean hoanTatManHinh;
    private int phutDungDangDung;
    private boolean daBaoMatQuyen;
    private long lanTatBu;
    /** Lúc bắt đầu hoãn nghỉ vì gọi qua ứng dụng. 0 = không hoãn. */
    private long hoanTuLuc;
    private boolean daGhiHoan;
    private Configuration cauHinhMan;
    /** Popup đã được kéo tới đâu (px). keoY âm = chưa kéo, để ở chỗ mặc định. */
    private int keoX, keoY = -1;

    private BroadcastReceiver batTatManHinh;
    private AudioFocusRequest tieuDiemAmThanh;

    /* ==================== VÒNG ĐỜI ==================== */

    /** Dựng dịch vụ nếu app đang bật (hoặc đang chạy và cần được báo là đã tắt). */
    public static void goi(Context ctx, String hanhDong) {
        if (!dangChay && !new CauHinh(ctx).ngatQuangBat()) return;
        try {
            ctx.startForegroundService(new Intent(ctx, DichVuKhoa.class).setAction(hanhDong));
        } catch (Exception e) {
            // Từ Android 12, app chạy nền chỉ được dựng dịch vụ trong vài
            // trường hợp miễn trừ. Nhịp hồi phục sau sẽ thử lại.
            NhatKy.ghi(ctx, "loi-dung-dich-vu", hanhDong + ": " + e.getMessage());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        dangChay = true;
        DonBanCu.chay(this);
        ch = new CauHinh(this);
        nq = new NgatQuang(ch);
        mk = new MatKhau(this);
        wm = getSystemService(WindowManager.class);
        cauHinhMan = new Configuration(getResources().getConfiguration());
        phutDungDangDung = ch.nqPhutDung();
        taoKenh();
        dangKyManHinh();
    }

    @Override
    public int onStartCommand(Intent intent, int co, int id) {
        // Phải gọi ngay, nếu không hệ thống giết tiến trình sau 5 giây.
        chayNen();
        String viec = intent != null ? intent.getAction() : HANH_DONG_CANH_GIU;
        if (!ch.ngatQuangBat()) {
            tatHan();
            return START_NOT_STICKY;
        }
        if (HANH_DONG_THONG_BAO_BI_VUOT.equals(viec)) return START_STICKY;
        if (HANH_DONG_DOI_THIET_LAP.equals(viec)) doiThietLap();
        soatLaiToanBo();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /**
     * Vuốt app khỏi danh sách gần đây: Android có thể giết luôn tiến trình. Hẹn
     * dựng lại sau 2 giây, vì cả tác dụng của app nằm ở chỗ nó luôn chạy.
     */
    @Override
    public void onTaskRemoved(Intent y) {
        if (ch.ngatQuangBat()) {
            NhatKy.ghi(this, "vuot-khoi-gan-day", "hẹn dựng lại dịch vụ sau 2 giây");
            try {
                AlarmManager am = getSystemService(AlarmManager.class);
                PendingIntent pi = PendingIntent.getForegroundService(this, 9100,
                        new Intent(this, DichVuKhoa.class).setAction(HANH_DONG_CANH_GIU),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 2000, pi);
            } catch (Exception e) {
                NhatKy.ghi(this, "loi-dung-lai", String.valueOf(e.getMessage()));
            }
        }
        super.onTaskRemoved(y);
    }

    @Override
    public void onDestroy() {
        dangChay = false;
        if (batTatManHinh != null) {
            try { unregisterReceiver(batTatManHinh); } catch (Exception ignore) { }
        }
        // Chốt nốt quãng đang dùng dở, đừng để mất thời gian đã đếm.
        if (ch.nqBatDauPhien() > 0) nq.checkpoint(System.currentTimeMillis());
        nhaAmThanh();
        goMoiLop();
        tay.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Người dùng tắt app: chốt số, gỡ hết, không để lại báo thức nào. */
    private void tatHan() {
        long bayGio = System.currentTimeMillis();
        NhatKy.ghi(this, "tat", "người dùng tắt dùng ngắt quãng");
        if (nq.dangNghi(bayGio)) nq.ketThucNghi(bayGio, false);
        nq.ngungDem(bayGio);
        demToi = 0;
        dungNhip();
        dungCanhGacNghi();
        dungCanhGacMoKhoa();
        goMoiLop();
        nhaAmThanh();
        huyThongBao(ID_NGAT_QUANG);
        LenLich.huyHet(this);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /**
     * Thiết lập vừa đổi: đồng hồ, cảnh báo và báo thức đang chạy đều tính theo
     * số cũ, bỏ hết để {@link #soatLaiToanBo} dựng lại từ đầu.
     */
    private void doiThietLap() {
        long bayGio = System.currentTimeMillis();
        nq.doiHanMuc(bayGio, phutDungDangDung);
        phutDungDangDung = ch.nqPhutDung();
        NhatKy.ghi(this, "doi-thiet-lap", "dùng " + ch.nqPhutDung() + ", nghỉ " + ch.nqPhutNghi()
                + ", còn " + CauHinh.doDaiGiay(Math.max(0, nq.conLai(bayGio))));
        // Đang đếm ngược mà thiết lập mới không cho thêm giờ thì đếm tiếp chỗ cũ.
        // Nếu không, gạt qua gạt lại một công tắc là hoãn nghỉ được mãi.
        if (nq.conLai(bayGio) > demNguoc() + 500) demToi = 0;
        daCanhBaoDot = false;
        goLopDemNguoc();
        goLopCanhBao();
        dungNhip();
        // Khung giờ mới không gồm lúc này: đóng phiên, không ai đếm nữa.
        if (!nq.dangApDung(bayGio)) {
            nq.ngungDem(bayGio);
            demToi = 0;
        }
    }

    /** Soát lại mọi thứ từ trạng thái đã lưu. Gọi bao nhiêu lần cũng được. */
    private void soatLaiToanBo() {
        long bayGio = System.currentTimeMillis();
        LenLich.datNen(this, ch);
        nq.chinhDongHo(bayGio);
        ghiTrangThai(bayGio);

        if (ch.nqKetThucNghi() > 0) {
            // Quãng nghỉ vừa hết thì xử lý ngay trong lượt báo thức này: màn hình
            // tắt là CPU ngủ, nhịp Handler đứng im, đợi nó thì không báo kịp.
            if (nq.dangNghi(bayGio)) batCanhGacNghi();
            else hetNghi(bayGio);
            return;
        }
        if (!manHinhDangBat()) {
            // Dịch vụ chết giữa phiên rồi dựng lại lúc màn hình đã tắt.
            if (ch.nqBatDauPhien() > 0) nq.dungDem(bayGio);
            return;
        }
        // Nhịp đang chạy thì để yên, nó tự soát đúng lúc.
        if (nhip != null) return;
        if (mayDangKhoa()) batCanhGacMoKhoa();
        else manHinhVaoDung(bayGio);
    }

    /** Một dòng nhật ký đủ để chẩn đoán từ xa. */
    private void ghiTrangThai(long bayGio) {
        NhatKy.ghi(this, "trang-thai", "đã dùng " + CauHinh.doDaiGiay(nq.daDung(bayGio))
                + "/" + ch.nqPhutDung() + " phút, cách tính " + ch.nqCheDo()
                + (nq.dangNghi(bayGio) ? ", đang nghỉ" : "")
                + (nq.dangApDung(bayGio) ? "" : ", NGOÀI khung giờ")
                + (manHinhDangBat() ? ", màn hình bật" : ", màn hình tắt")
                + (nhip != null ? ", nhịp đang chạy" : ""));
    }

    /* ==================== THÔNG BÁO ==================== */

    private void taoKenh() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel nen = new NotificationChannel(KENH_NEN,
                getString(R.string.kenh_nen), NotificationManager.IMPORTANCE_MIN);
        nen.setShowBadge(false);
        nen.setSound(null, null);
        nen.enableVibration(false);
        nen.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        nm.createNotificationChannel(nen);

        NotificationChannel cb = new NotificationChannel(KENH_CANH_BAO,
                getString(R.string.kenh_canh_bao), NotificationManager.IMPORTANCE_HIGH);
        cb.enableVibration(true);
        nm.createNotificationChannel(cb);
    }

    private PendingIntent moApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, ChinhActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void chayNen() {
        Notification.Builder b = new Notification.Builder(this, KENH_NEN)
                .setContentTitle(getString(R.string.ten_app))
                .setContentText(getString(R.string.tb_nen, ch.nqPhutDung(), ch.nqPhutNghi()))
                .setSmallIcon(R.drawable.bieu_tuong)
                .setContentIntent(moApp())
                .setOngoing(true)
                // Vuốt bỏ thì cứ để nó biến mất, dịch vụ vẫn chạy y nguyên.
                .setDeleteIntent(PendingIntent.getForegroundService(this, 9200,
                        new Intent(this, DichVuKhoa.class).setAction(HANH_DONG_THONG_BAO_BI_VUOT),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NEN, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_NEN, b.build());
        }
    }

    private void bao(int id, String tieuDe, String noi, PendingIntent mo) {
        getSystemService(NotificationManager.class).notify(id,
                new Notification.Builder(this, KENH_CANH_BAO)
                        .setContentTitle(tieuDe)
                        .setContentText(noi)
                        .setStyle(new Notification.BigTextStyle().bigText(noi))
                        .setSmallIcon(R.drawable.bieu_tuong)
                        .setContentIntent(mo)
                        .setAutoCancel(true)
                        .setTimeoutAfter(10 * 60_000L)
                        .build());
    }

    private void huyThongBao(int id) {
        getSystemService(NotificationManager.class).cancel(id);
    }

    /* ==================== THEO DÕI MÀN HÌNH ==================== */

    private void dangKyManHinh() {
        batTatManHinh = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                long bayGio = System.currentTimeMillis();
                String viec = String.valueOf(intent.getAction());
                NhatKy.ghi(DichVuKhoa.this, "tin-man-hinh",
                        viec.substring(viec.lastIndexOf('.') + 1));
                if (Intent.ACTION_SCREEN_OFF.equals(viec)) {
                    manHinhTat(bayGio);
                } else if (mayDangKhoa()) {
                    batCanhGacMoKhoa();
                } else {
                    manHinhVaoDung(bayGio);
                }
            }
        };
        IntentFilter loc = new IntentFilter();
        loc.addAction(Intent.ACTION_SCREEN_ON);
        loc.addAction(Intent.ACTION_SCREEN_OFF);
        loc.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(batTatManHinh, loc, Context.RECEIVER_NOT_EXPORTED);
    }

    private void manHinhVaoDung(long bayGio) {
        dungCanhGacMoKhoa();
        duocHoan(bayGio);   // cuộc gọi kết thúc lúc màn hình tắt thì xoá mốc hoãn cũ
        if (ch.nqKetThucNghi() > 0) {
            if (canhGacNghi == null) batCanhGacNghi();
            return;
        }
        if (nhip != null || !nq.dangApDung(bayGio)) return;
        nq.batDauDung(bayGio);
        daCanhBaoDot = false;
        batNhip();
    }

    private void manHinhTat(long bayGio) {
        nq.dungDem(bayGio);
        duocHoan(bayGio);
        demToi = 0;
        hoanTatManHinh = false;
        dungNhip();
        dungCanhGacMoKhoa();
        goMoiLop();   // màn hình tắt rồi thì lớp phủ để đó vô nghĩa
    }

    /**
     * Ngóng lúc người dùng mở xong khoá màn hình của Android. Máy Samsung của
     * người dùng không gửi USER_PRESENT, nên không có tin nào báo lúc mở khoá
     * xong — phải tự nhìn, mỗi giây một lần, chỉ trong lúc chờ.
     */
    private void batCanhGacMoKhoa() {
        dungCanhGacMoKhoa();
        long bayGio = System.currentTimeMillis();
        if (!nq.dangApDung(bayGio) || ch.nqKetThucNghi() > 0) return;
        canhGacMoKhoa = new Runnable() {
            @Override
            public void run() {
                if (!manHinhDangBat()) {
                    canhGacMoKhoa = null;
                } else if (!mayDangKhoa()) {
                    canhGacMoKhoa = null;
                    manHinhVaoDung(System.currentTimeMillis());
                } else {
                    tay.postDelayed(this, 1000);
                }
            }
        };
        tay.postDelayed(canhGacMoKhoa, 1000);
    }

    private void dungCanhGacMoKhoa() {
        if (canhGacMoKhoa != null) tay.removeCallbacks(canhGacMoKhoa);
        canhGacMoKhoa = null;
    }

    /* ==================== ĐẾM MỘT ĐỢT DÙNG ==================== */

    private void batNhip() {
        dungNhip();
        long bayGio = System.currentTimeMillis();
        if (!nq.dangApDung(bayGio)) return;
        NhatKy.ghi(this, "bat-nhip", "còn " + CauHinh.doDaiGiay(Math.max(0, nq.conLai(bayGio)))
                + "/" + ch.nqPhutDung() + " phút");
        datBaoThucDuPhong(bayGio);
        nhip = new Runnable() {
            @Override
            public void run() {
                long cho = soat(System.currentTimeMillis());
                if (nhip != this) return;   // vừa bị thay bằng nhịp khác
                if (cho > 0) tay.postDelayed(this, cho);
                else dungNhip();
            }
        };
        tay.post(nhip);
    }

    private void dungNhip() {
        if (nhip != null) tay.removeCallbacks(nhip);
        nhip = null;
        LenLich.huyHetHan(this);
    }

    /** Nhịp Handler chết theo dịch vụ; báo thức thì AlarmManager tự giữ. */
    private void datBaoThucDuPhong(long bayGio) {
        long con = nq.conLai(bayGio);
        if (con > 0) LenLich.datHetHan(this, bayGio + con);
    }

    /** Trả về số mili giây tới lần soát kế tiếp. 0 nghĩa là thôi soát. */
    private long soat(long bayGio) {
        if (!nq.dangApDung(bayGio)) {
            // Hết khung giờ giữa lúc đang dùng: đóng phiên, đừng cộng tiếp.
            nq.ngungDem(bayGio);
            demToi = 0;
            goMoiLop();
            return 0;
        }
        nq.checkpoint(bayGio);
        long con = nq.conLai(bayGio);

        if (demToi == 0 && con > demNguoc() + 500) {
            canhBaoNeuToiLuc(bayGio, con);
            long cho = Math.max(SOAT_DAY, Math.min(SOAT_THUA, con / 3));
            // Đừng nhảy qua mốc cảnh báo và mốc đếm ngược.
            long toiCanhBao = con - ch.nqCanhBaoPhut() * 60_000L;
            if (!daCanhBaoDot && toiCanhBao > 0) cho = Math.min(cho, toiCanhBao);
            return Math.max(500, Math.min(cho, con - demNguoc()));
        }

        if (nq.nghiKhongDangKhoa()) {
            // Cách tính bớt giờ nghỉ: đã tắt màn hình gần đủ quãng nghỉ trước
            // đó rồi, không khoá nữa mà mở đợt mới luôn.
            if (con > 0) return Math.max(200, con);
            long daTru = ch.nqNghiDaiNhat();
            nq.boQuaNghi(bayGio);
            daCanhBaoDot = false;
            goLopCanhBao();
            dongMatKhau(false);
            NhatKy.ghi(this, "bo-qua-nghi", "đã tắt màn hình " + CauHinh.doDaiGiay(daTru));
            Toast.makeText(this, getString(R.string.bo_qua_nghi, ch.nqPhutDung()),
                    Toast.LENGTH_LONG).show();
            datBaoThucDuPhong(bayGio);
            return SOAT_DAY;
        }

        if (duocHoan(bayGio)) {
            hoanNghi();
            return SOAT_DAY;
        }
        if (demToi == 0) {
            demToi = bayGio + Math.max(con, demNguoc());
            NhatKy.ghi(this, "dem-nguoc", (demToi - bayGio) / 1000 + " giây");
            rung(150);
        }
        if (bayGio >= demToi) {
            vaoNghi(bayGio);
            return 0;
        }
        hienDemNguoc();
        return Math.max(50, Math.min(500, demToi - bayGio));
    }

    /** Đếm ngược trước khi nghỉ. Luôn cho đủ chừng này, kể cả khi đã quá hạn. */
    private long demNguoc() {
        return ch.nqGiayDem() * 1000L;
    }

    private void hoanNghi() {
        if (!daGhiHoan) NhatKy.ghi(this, "hoan-nghi", "đang gọi điện");
        daGhiHoan = true;
        demToi = 0;
        goLopDemNguoc();
        goLopCanhBao();
        dongMatKhau(false);
    }

    private void canhBaoNeuToiLuc(long bayGio, long con) {
        if (daCanhBaoDot) return;
        // Vừa siết hạn mức nên chỉ còn một phút: cảnh báo dù đang tắt cảnh báo.
        long truoc = Math.max(ch.nqCanhBaoPhut() * 60_000L,
                ch.nqHanAn() > bayGio ? NgatQuang.HAN_AN : 0);
        if (truoc <= 0 || con > truoc + 500) return;
        if (duocHoan(bayGio)) return;
        daCanhBaoDot = true;

        int phut = (int) Math.max(1, Math.round(con / 60_000.0));
        // Cách tính bớt giờ nghỉ có thể chỉ còn phải nghỉ 1 phút — nói đúng số đó.
        int nghi = (int) Math.max(1, Math.round(nq.doDaiNghi() / 60_000.0));
        String tieuDe = getString(R.string.cb_tieu_de, phut);
        String noi = getString(R.string.cb_noi, nghi);
        NhatKy.ghi(this, "canh-bao", tieuDe);
        rung(250);
        // Thông báo nổi của hệ thống hiện đúng chỗ dải cảnh báo và che mất nút,
        // nên chỉ dùng khi không dựng được dải.
        if (!hienCanhBao(tieuDe, noi)) bao(ID_NGAT_QUANG, tieuDe, noi, moApp());
    }

    /* ==================== QUÃNG NGHỈ ==================== */

    private void vaoNghi(long bayGio) {
        demToi = 0;
        daCanhBaoDot = false;
        daBaoMatQuyen = false;
        lanTatBu = 0;
        goLopDemNguoc();
        goLopCanhBao();
        nq.batDauNghi(bayGio);
        LenLich.datHetNghi(this, ch.nqKetThucNghi());
        NhatKy.ghi(this, "vao-nghi", "nghỉ " + CauHinh.doDaiGiay(nq.conNghi(bayGio))
                + (ch.nqNghiDaTru() > 0
                ? ", đã trừ " + CauHinh.doDaiGiay(ch.nqNghiDaTru()) : ""));
        chanAmThanh();
        batCanhGacNghi();
        if (lopMatKhau != null) {
            // Đang gõ dở mật khẩu: ô đó tự chuyển nền đục làm màn chắn, chưa
            // tắt màn hình để còn gõ nốt.
            hoanTatManHinh = true;
            veMatKhau();
        } else {
            hienNghi();
            tatManHinh();
        }
    }

    /**
     * Vòng canh quãng nghỉ, mỗi giây một lần. Không tin vào tin bật màn hình mà
     * tự nhìn: hễ màn hình sáng, máy đã mở khoá mà không có gì che thì che lại.
     */
    private void batCanhGacNghi() {
        dungCanhGacNghi();
        canhGacNghi = new Runnable() {
            @Override
            public void run() {
                long bayGio = System.currentTimeMillis();
                nq.chinhDongHo(bayGio);
                if (!nq.dangNghi(bayGio)) {
                    hetNghi(bayGio);
                    return;
                }
                if (duocHoan(bayGio)) {
                    // Có cuộc gọi: nhường màn hình, đồng hồ nghỉ vẫn chạy.
                    goLopNghi();
                    dongMatKhau(false);
                } else if (manHinhDangBat() && !mayDangKhoa()) {
                    chanQuangNghi(bayGio);
                }
                tay.postDelayed(this, 1000);
            }
        };
        tay.post(canhGacNghi);
    }

    private void dungCanhGacNghi() {
        if (canhGacNghi != null) tay.removeCallbacks(canhGacNghi);
        canhGacNghi = null;
    }

    private void hetNghi(long bayGio) {
        boolean dangDung = manHinhDangBat() && !mayDangKhoa() && nq.dangApDung(bayGio);
        boolean vuaXong = bayGio - ch.nqKetThucNghi() < 60_000L;
        NhatKy.ghi(this, "het-nghi", dangDung ? "được dùng tiếp" : "máy đang không dùng");
        dungCanhGacNghi();
        LenLich.huyHetNghi(this);
        nq.ketThucNghi(bayGio, dangDung);
        hoanTatManHinh = false;
        goLopNghi();
        dongMatKhau(false);
        nhaAmThanh();
        if (vuaXong) {
            rung(200);
            bao(ID_NGAT_QUANG, getString(R.string.het_nghi),
                    getString(R.string.het_nghi_noi, ch.nqPhutDung()), moApp());
        }
        if (dangDung) batNhip();
        else if (manHinhDangBat()) batCanhGacMoKhoa();
    }

    /**
     * Che màn hình trong quãng nghỉ. Xét QUYỀN trước, không xét trạng thái lớp
     * phủ: gỡ quyền xong thì cửa sổ đã mất nhưng isAttachedToWindow() vẫn đúng.
     */
    private void chanQuangNghi(long bayGio) {
        if (Settings.canDrawOverlays(this)) {
            if (!conTrenMan(lopMatKhau)) hienNghi();
            return;
        }
        goMoiLop();
        if (!daBaoMatQuyen) {
            daBaoMatQuyen = true;
            ch.nqTangSoNeTranh();
            NhatKy.ghi(this, "mat-quyen", "mất quyền lớp phủ giữa quãng nghỉ, chuyển sang tắt màn hình");
            bao(ID_MAT_QUYEN, getString(R.string.mat_quyen), getString(R.string.mat_quyen_noi),
                    PendingIntent.getActivity(this, 9300,
                            new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        if (bayGio - lanTatBu >= GIAN_CACH_TAT_BU) {
            lanTatBu = bayGio;
            tatManHinh();
        }
    }

    /* ==================== THOÁT KHẨN CẤP ==================== */

    /** Gắn nút thoát khẩn cấp ở cả ba lớp phủ: còn lượt, hết lượt, hoặc không cho. */
    private void ganNutThoat(final Button nut) {
        final long hienLuc = SystemClock.elapsedRealtime();
        if (ch.nqKhanCapMoiNgay() <= 0) {
            nut.setVisibility(View.GONE);
            return;
        }
        if (!nq.conLuotKhanCap()) {
            LopPhu.khoaNutThoat(nut);
            return;
        }
        LopPhu.datNutThoat(nut);
        nut.setOnClickListener(v -> {
            if (SystemClock.elapsedRealtime() - hienLuc < BO_QUA_CHAM) return;
            if (mk.daDat()) {
                moMatKhau("");
                return;
            }
            // Nâng từ bản cũ mà chưa đặt mật khẩu thì không thể đòi mật khẩu;
            // giữ cách cũ là bấm hai lần, trong app có nhắc đặt.
            if (nut.getTag() == null) {
                nut.setTag(Boolean.TRUE);
                nut.setText(R.string.bam_lan_nua);
                tay.postDelayed(() -> {
                    nut.setTag(null);
                    LopPhu.datNutThoat(nut);
                }, 5000L);
            } else {
                thoatKhanCap();
            }
        });
    }

    private void thoatKhanCap() {
        long bayGio = System.currentTimeMillis();
        if (!nq.conLuotKhanCap()) return;
        boolean dangNghi = nq.dangNghi(bayGio);
        nq.thoatKhanCap(bayGio, nq.dangApDung(bayGio));
        NhatKy.ghi(this, "thoat-khan-cap", (dangNghi ? "giữa quãng nghỉ" : "trước khi nghỉ")
                + ", còn " + nq.luotKhanCapConLai() + " lượt");
        demToi = 0;
        hoanTatManHinh = false;
        daCanhBaoDot = false;
        dungCanhGacNghi();
        LenLich.huyHetNghi(this);
        goMoiLop();
        nhaAmThanh();
        batNhip();
        Toast.makeText(this, getString(R.string.da_thoat, ch.nqPhutDung(), nq.luotKhanCapConLai()),
                Toast.LENGTH_LONG).show();
    }

    /**
     * Ô mật khẩu là một cửa sổ riêng, dùng chung cho cả ba chỗ. Khi nó mở thì
     * dải cảnh báo, đồng hồ và màn nghỉ đều nhường: chính nó hiện giờ còn lại,
     * và khi tới giờ nghỉ thì chính nó là màn chắn.
     */
    private void moMatKhau(String chuSan) {
        if (lopMatKhau != null || !Settings.canDrawOverlays(this)) return;

        KhungPhu khung = new KhungPhu(giaoDien(), () -> dongMatKhau(true));
        LayoutInflater.from(khung.getContext()).inflate(R.layout.lop_phu_mat_khau, khung, true);
        final HopMatKhau hop = new HopMatKhau(khung,
                getString(R.string.thoat_khan_cap),
                getString(R.string.thoat_phu, nq.luotKhanCapConLai()),
                getString(R.string.dung_tiep, ch.nqPhutDung()),
                () -> { if (lopMatKhau != null) thoatKhanCap(); },
                () -> dongMatKhau(true));
        hop.o.setText(chuSan);
        hop.o.setSelection(chuSan.length());
        hop.khiGoPhim(this::henHetGioGo);

        // Cửa sổ kín màn không tự co cho bàn phím, phải tự đo rồi tự chừa chỗ.
        WindowManager.LayoutParams lp = thamSoKinMan();
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE;
        if (!them(khung, lp, "mat-khau")) return;
        lopMatKhau = khung;
        hopMatKhau = hop;

        final View vung = khung.findViewById(R.id.mk_vung);
        gioiHanRong(khung.findViewById(R.id.mk_cot));
        GiaoDien.theoDoiBanPhim(khung, cao -> vung.setPadding(0, 0, 0, cao));
        khung.getViewTreeObserver().addOnWindowFocusChangeListener(co -> {
            if (co && hopMatKhau == hop) hop.moBanPhim();
        });

        goLopCanhBao();
        goLopDemNguoc();
        goLopNghi();
        henHetGioGo();
        nhipMatKhau = new Runnable() {
            @Override
            public void run() {
                veMatKhau();
                tay.postDelayed(this, 250);
            }
        };
        tay.post(nhipMatKhau);
    }

    private void henHetGioGo() {
        tay.removeCallbacks(hetGioGo);
        tay.postDelayed(hetGioGo, CHO_GO);
    }

    /** Dải giờ còn lại phía trên ô mật khẩu, và nền đục khi đã vào nghỉ. */
    private void veMatKhau() {
        if (lopMatKhau == null) return;
        long bayGio = System.currentTimeMillis();
        boolean nghi = nq.dangNghi(bayGio);
        long con = nghi ? nq.conNghi(bayGio)
                : demToi > 0 ? demToi - bayGio : nq.conLai(bayGio);
        lopMatKhau.findViewById(R.id.mk_nen).setBackgroundColor(
                nghi ? KieuGiaoDien.mau(lopMatKhau.getContext(), R.attr.cNenNghi) : getColor(R.color.nen_mo));
        TextView nhan = lopMatKhau.findViewById(R.id.mk_dai_nhan);
        nhan.setText(nghi ? R.string.dang_nghi_con : R.string.con_duoc_dung);
        ((TextView) lopMatKhau.findViewById(R.id.mk_dai_gio)).setText(CauHinh.phutGiay(con));
    }

    /**
     * @param nguoiDung người dùng bấm Quay lại hoặc bỏ dở (không phải do hệ
     *                  thống tự dọn): đang nghỉ thì trả màn nghỉ về, và tắt màn
     *                  hình nếu trước đó đã hoãn.
     */
    private void dongMatKhau(boolean nguoiDung) {
        if (nhipMatKhau != null) tay.removeCallbacks(nhipMatKhau);
        nhipMatKhau = null;
        tay.removeCallbacks(hetGioGo);
        if (lopMatKhau == null) return;
        View cu = lopMatKhau;
        hopMatKhau.anBanPhim();
        lopMatKhau = null;
        hopMatKhau = null;
        if (nguoiDung && nq.dangNghi(System.currentTimeMillis())) {
            hienNghi();
            go(cu);
            if (hoanTatManHinh) tatManHinh();
            hoanTatManHinh = false;
            return;
        }
        go(cu);
    }

    /* ==================== CÁC LỚP PHỦ ==================== */

    /** Dải cảnh báo trước khi hết đợt. Trả về false nếu không dựng được. */
    private boolean hienCanhBao(String tieuDe, String noi) {
        if (lopMatKhau != null) return true;
        goLopCanhBao();
        float phan = nq.conLai(System.currentTimeMillis()) / (ch.nqPhutDung() * 60_000f);
        View v = LopPhu.canhBao(this, ch.giaoDien(), tieuDe, noi, phan);
        v.findViewById(R.id.cb_da_hieu).setOnClickListener(x -> goLopCanhBao());
        ganNutThoat(v.findViewById(R.id.nut_thoat));
        if (!themPopup(v, "canh-bao")) return false;
        lopCanhBao = v;
        tay.removeCallbacks(tuAnCanhBao);
        tay.postDelayed(tuAnCanhBao, HIEN_CANH_BAO);
        return true;
    }

    private void goLopCanhBao() {
        tay.removeCallbacks(tuAnCanhBao);
        go(lopCanhBao);
        lopCanhBao = null;
    }

    /** Thanh đếm ngược, cùng chỗ và cùng dáng với dải cảnh báo. */
    private void hienDemNguoc() {
        if (lopMatKhau != null || lopDemNguoc != null) return;
        final int tong = ch.nqGiayDem();
        final View v = LopPhu.demNguoc(this, ch.giaoDien(), tong);
        ganNutThoat(v.findViewById(R.id.nut_thoat));
        goLopCanhBao();
        if (!themPopup(v, "dem-nguoc")) return;
        lopDemNguoc = v;
        nhipDemNguoc = new Runnable() {
            @Override
            public void run() {
                long con = demToi - System.currentTimeMillis();
                LopPhu.veDemNguoc(v, (int) Math.max(0, (con + 999) / 1000), tong);
                tay.postDelayed(this, 200);
            }
        };
        tay.post(nhipDemNguoc);
    }

    private void goLopDemNguoc() {
        if (nhipDemNguoc != null) tay.removeCallbacks(nhipDemNguoc);
        nhipDemNguoc = null;
        go(lopDemNguoc);
        lopDemNguoc = null;
    }

    /** Màn nghỉ: đồng hồ, lời nhắc và nút thoát khẩn cấp. Hết giờ tự tan. */
    private void hienNghi() {
        if (conTrenMan(lopNghi)) return;
        goLopNghi();
        final KhungPhu khung = new KhungPhu(giaoDien(), () -> { });
        long daTru = ch.nqNghiDaTru();
        LopPhu.nghi(khung, ch.giaoDien(), daTru > 0
                ? getString(R.string.da_tru, CauHinh.doDaiGiay(daTru)) + "\n" + getString(R.string.loi_nhac)
                : getString(R.string.loi_nhac));
        ganNutThoat(khung.findViewById(R.id.nut_thoat));

        if (!them(khung, thamSoKinMan(), "nghi")) return;
        lopNghi = khung;
        nhipNghi = new Runnable() {
            @Override
            public void run() {
                long con = nq.conNghi(System.currentTimeMillis());
                long dai = Math.max(1, Math.max(ch.nqDoDaiNghi(), con));
                LopPhu.veNghi(khung, con / (float) dai, CauHinh.phutGiay(con),
                        getString(R.string.dung_lai_luc, CauHinh.gioPhut(ch.nqKetThucNghi())));
                tay.postDelayed(this, 500);
            }
        };
        nhipNghi.run();
    }

    private void goLopNghi() {
        if (nhipNghi != null) tay.removeCallbacks(nhipNghi);
        nhipNghi = null;
        go(lopNghi);
        lopNghi = null;
    }

    private void goMoiLop() {
        goLopCanhBao();
        goLopDemNguoc();
        goLopNghi();
        dongMatKhau(false);
    }

    private Context giaoDien() {
        return KieuGiaoDien.boc(this, ch.giaoDien());
    }

    /**
     * Popup cảnh báo và đếm ngược: nắm chỗ nào ngoài các nút cũng kéo đi được,
     * để không che thứ đang cần xem. Hai popup dùng chung vị trí đã kéo.
     */
    @SuppressLint("ClickableViewAccessibility")
    private boolean themPopup(final View v, String ten) {
        final WindowManager.LayoutParams lp = thamSoDai();
        if (!them(v, lp, ten)) return false;
        // Popup này có thể cao hơn popup trước: kéo vào lại trong màn hình.
        v.post(() -> datViTri(v, lp, lp.x, lp.y));
        v.setOnTouchListener(new View.OnTouchListener() {
            private float chamX, chamY;
            private int dauX, dauY;

            @Override
            public boolean onTouch(View x, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        chamX = e.getRawX();
                        chamY = e.getRawY();
                        dauX = lp.x;
                        dauY = lp.y;
                        // Đang kéo thì đừng tự biến mất dưới ngón tay.
                        if (v == lopCanhBao) tay.removeCallbacks(tuAnCanhBao);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        datViTri(v, lp, dauX + Math.round(e.getRawX() - chamX),
                                dauY + Math.round(e.getRawY() - chamY));
                        keoX = lp.x;
                        keoY = lp.y;
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (v == lopCanhBao) tay.postDelayed(tuAnCanhBao, HIEN_CANH_BAO);
                        break;
                    default:
                }
                return true;
            }
        });
        return true;
    }

    /** Đặt popup, giữ trọn trong màn hình để nút thoát không bao giờ khuất. */
    private void datViTri(View v, WindowManager.LayoutParams lp, int x, int y) {
        if (!v.isAttachedToWindow()) return;
        int rong, cao;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowMetrics m = wm.getMaximumWindowMetrics();
            Insets i = m.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            rong = m.getBounds().width() - i.left - i.right;
            cao = m.getBounds().height() - i.top - i.bottom;
        } else {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            rong = dm.widthPixels;
            cao = dm.heightPixels - dp(24);
        }
        int lechX = Math.max(0, (rong - v.getWidth()) / 2);
        int xMoi = Math.max(-lechX, Math.min(lechX, x));
        int yMoi = Math.max(0, Math.min(Math.max(0, cao - v.getHeight()), y));
        if (xMoi == lp.x && yMoi == lp.y) return;
        lp.x = xMoi;
        lp.y = yMoi;
        try { wm.updateViewLayout(v, lp); } catch (Exception ignore) { }
    }

    /**
     * Dải ngang, mặc định ở đỉnh màn hình. Không giành tiêu điểm và không cản chạm bên
     * ngoài dải, để việc đang làm dở vẫn làm tiếp được. Không có
     * FLAG_LAYOUT_IN_SCREEN nên hệ thống tự đặt dưới thanh trạng thái và camera.
     */
    private WindowManager.LayoutParams thamSoDai() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                Math.min(dm.widthPixels, dp(440)),   // đã gồm lề 10dp mỗi bên cho bóng đổ
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.x = keoX;
        lp.y = keoY < 0 ? dp(2) : keoY;
        return lp;
    }

    /**
     * Cửa sổ che kín cả thanh trạng thái, thanh điều hướng và vùng camera, nhận
     * tiêu điểm để bắt được cử chỉ Quay lại. Dùng TRANSLUCENT với nền đục trong
     * layout: kiểu OPAQUE bị Samsung vẽ tối đi thấy rõ.
     */
    private static WindowManager.LayoutParams thamSoKinMan() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    private void gioiHanRong(View cot) {
        int rong = Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(420));
        cot.getLayoutParams().width = rong;
        cot.requestLayout();
    }

    private boolean them(View v, WindowManager.LayoutParams lp, String ten) {
        if (!Settings.canDrawOverlays(this)) {
            NhatKy.ghi(this, "loi-lop-phu", ten + ": thiếu quyền hiển thị");
            return false;
        }
        try {
            wm.addView(v, lp);
            return true;
        } catch (Exception e) {
            NhatKy.ghi(this, "loi-lop-phu", ten + ": " + e.getMessage());
            return false;
        }
    }

    private void go(View v) {
        if (v == null) return;
        try { wm.removeView(v); } catch (Exception ignore) { }
    }

    private boolean conTrenMan(View v) {
        return v != null && v.isAttachedToWindow();
    }

    /** Gập, mở máy hoặc xoay ngang: dựng lại lớp đang hiện theo khổ mới, giữ chữ đang gõ. */
    @Override
    public void onConfigurationChanged(Configuration moi) {
        super.onConfigurationChanged(moi);
        int doi = moi.diff(cauHinhMan);
        cauHinhMan = new Configuration(moi);
        if ((doi & (android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE
                | android.content.pm.ActivityInfo.CONFIG_ORIENTATION
                | android.content.pm.ActivityInfo.CONFIG_DENSITY
                | android.content.pm.ActivityInfo.CONFIG_UI_MODE
                | android.content.pm.ActivityInfo.CONFIG_FONT_SCALE)) == 0) return;

        keoX = 0;   // khổ màn khác rồi, chỗ đã kéo không còn nghĩa
        keoY = -1;
        if (lopMatKhau != null) {
            String chu = hopMatKhau.o.getText().toString();
            View cu = lopMatKhau;
            if (nhipMatKhau != null) tay.removeCallbacks(nhipMatKhau);
            lopMatKhau = null;
            hopMatKhau = null;
            moMatKhau(chu);
            go(cu);
        }
        if (lopNghi != null) {
            View cu = lopNghi;
            if (nhipNghi != null) tay.removeCallbacks(nhipNghi);
            lopNghi = null;
            hienNghi();
            go(cu);
        }
        if (lopDemNguoc != null) {
            goLopDemNguoc();
            hienDemNguoc();
        }
        if (lopCanhBao != null) {
            String a = ((TextView) lopCanhBao.findViewById(R.id.cb_tieu_de)).getText().toString();
            String b = ((TextView) lopCanhBao.findViewById(R.id.cb_noi)).getText().toString();
            hienCanhBao(a, b);
        }
    }

    /* ==================== LẶT VẶT ==================== */

    private void tatManHinh() {
        if (!QuanTriReceiver.khoaNgay(this)) {
            NhatKy.ghi(this, "khong-tat-duoc", "thiếu quyền tắt màn hình");
        }
    }

    /**
     * Giành quyền phát âm thanh để app khác (YouTube, nhạc...) phải dừng: tắt
     * màn hình không hề dừng âm thanh, mà màn nghỉ lại che mất nút tạm dừng.
     * AUDIOFOCUS_GAIN (không phải TRANSIENT) để app kia không tự phát lại.
     */
    private void chanAmThanh() {
        if (!ch.chanAmThanhBat() || tieuDiemAmThanh != null) return;
        AudioManager am = getSystemService(AudioManager.class);
        try {
            AudioFocusRequest yc = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_UNKNOWN)
                            .build())
                    .setOnAudioFocusChangeListener(doi -> { })
                    .build();
            int ket = am.requestAudioFocus(yc);
            boolean duoc = ket == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            if (duoc) tieuDiemAmThanh = yc;
            NhatKy.ghi(this, "chan-am-thanh", duoc ? "đã giành, app khác phải dừng phát"
                    : "không giành được, kết quả " + ket);
        } catch (Exception e) {
            NhatKy.ghi(this, "loi-chan-am-thanh", String.valueOf(e.getMessage()));
        }
    }

    private void nhaAmThanh() {
        if (tieuDiemAmThanh == null) return;
        try {
            getSystemService(AudioManager.class).abandonAudioFocusRequest(tieuDiemAmThanh);
        } catch (Exception ignore) { }
        tieuDiemAmThanh = null;
    }

    /**
     * Có được hoãn nghỉ vì đang gọi điện không. Cuộc gọi di động thì hoãn tới
     * khi xong. MODE_IN_COMMUNICATION phải có trần: ứng dụng ghi âm, trợ lý
     * giọng nói, vài trò chơi cũng giữ chế độ này, hoãn vô hạn là có đường né.
     */
    private boolean duocHoan(long bayGio) {
        int che = getSystemService(AudioManager.class).getMode();
        boolean diDong = che == AudioManager.MODE_IN_CALL || che == AudioManager.MODE_RINGTONE;
        boolean ungDung = che == AudioManager.MODE_IN_COMMUNICATION;
        if (!ch.nqKhongKhoaKhiGoi() || (!diDong && !ungDung)) {
            hoanTuLuc = 0;
            daGhiHoan = false;
            return false;
        }
        if (diDong) return true;
        if (hoanTuLuc == 0) hoanTuLuc = bayGio;
        // Quá trần thì giữ nguyên mốc: chỉ hết chế độ gọi mới được hoãn lại từ đầu.
        return bayGio - hoanTuLuc < HOAN_TOI_DA;
    }

    private boolean manHinhDangBat() {
        return getSystemService(PowerManager.class).isInteractive();
    }

    private boolean mayDangKhoa() {
        return getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private void rung(int mili) {
        Vibrator v = getSystemService(Vibrator.class);
        if (v == null || !v.hasVibrator()) return;
        v.vibrate(VibrationEffect.createOneShot(mili, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
