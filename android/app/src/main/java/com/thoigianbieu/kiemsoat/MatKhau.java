package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Mật khẩu thoát khẩn cấp: băm, kiểm, hãm gõ sai, và đường đặt lại khi quên.
 *
 * Các bản trước lưu SHA-256 trần trong {@code maBam}. Mã đó vẫn dùng được; gõ
 * đúng lần đầu thì tự chuyển sang PBKDF2 có muối rồi xoá bản cũ.
 *
 * Hai chỗ phải chờ (gõ sai nhiều lần, quên mật khẩu) đo bằng thời gian máy đã
 * chạy chứ không bằng giờ trên đồng hồ: đồng hồ thì ai cũng vặn được, vặn tới
 * là khỏi chờ, vặn lùi là bị khoá oan hàng giờ.
 */
public class MatKhau {

    public static final int DAI_TOI_THIEU = 10;
    /** Quên mật khẩu thì chờ chừng này mới được đặt lại. */
    public static final long CHO_DAT_LAI = 15 * 60_000L;
    /** Đủ giờ mà không đặt lại thì quyền đặt lại hết hiệu lực sau chừng này. */
    private static final long HAN_DAT_LAI = 60 * 60_000L;
    private static final int SAI_TOI_DA = 5;
    private static final long PHAT_SAI = 30_000L;
    private static final int VONG_BAM = 60_000;

    private final Context ctx;
    private final SharedPreferences p;

    public MatKhau(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        p = this.ctx.getSharedPreferences(CauHinh.TEP, Context.MODE_PRIVATE);
    }

    public boolean daDat() {
        return !p.getString("mkBam", "").isEmpty() || laMaCu();
    }

    /** Đang dùng mã mở khoá đặt từ bản cũ, chưa gõ lần nào ở bản này. */
    public boolean laMaCu() {
        return !p.getString("maBam", "").isEmpty();
    }

    public void dat(String moi) {
        byte[] muoi = new byte[16];
        new SecureRandom().nextBytes(muoi);
        p.edit()
                .putString("mkMuoi", hex(muoi))
                .putString("mkBam", hex(bam(moi, muoi)))
                .remove("maBam").remove("mkQuenLuc").remove("mkQuenLan")
                .remove("mkSai").remove("mkKhoaToi")
                .apply();
    }

    /** Còn phải chờ bao lâu mới được thử tiếp, vì gõ sai quá nhiều. 0 = được thử. */
    public long conPhaiCho() {
        if (p.getInt("mkKhoaLan", -1) != lanKhoiDong()) return 0;
        return Math.max(0, p.getLong("mkKhoaToi", 0L) - SystemClock.elapsedRealtime());
    }

    /** Số lần máy đã khởi động: thời gian máy chạy chỉ so được trong cùng một lần. */
    private int lanKhoiDong() {
        return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    /** Đúng thì xoá số lần sai. Sai {@value #SAI_TOI_DA} lần liền thì phải chờ. */
    public boolean thu(String go) {
        if (conPhaiCho() > 0) return false;
        if (dung(go)) {
            if (laMaCu()) dat(go);
            p.edit().remove("mkSai").remove("mkKhoaToi").apply();
            return true;
        }
        int sai = p.getInt("mkSai", 0) + 1;
        SharedPreferences.Editor e = p.edit();
        if (sai >= SAI_TOI_DA) {
            e.putInt("mkSai", 0).putInt("mkKhoaLan", lanKhoiDong())
                    .putLong("mkKhoaToi", SystemClock.elapsedRealtime() + PHAT_SAI);
        } else {
            e.putInt("mkSai", sai);
        }
        e.apply();
        return false;
    }

    private boolean dung(String go) {
        if (go == null || go.isEmpty()) return false;
        String cu = p.getString("maBam", "");
        if (!cu.isEmpty()) return bangNhau(cu, bamCu(go));
        String dung = p.getString("mkBam", "");
        return !dung.isEmpty()
                && bangNhau(dung, hex(bam(go, tuHex(p.getString("mkMuoi", "")))));
    }

    /* ---------- quên mật khẩu ---------- */

    public void batDauQuen() {
        p.edit().putLong("mkQuenLuc", SystemClock.elapsedRealtime())
                .putInt("mkQuenLan", lanKhoiDong()).apply();
    }

    public void huyQuen() {
        p.edit().remove("mkQuenLuc").remove("mkQuenLan").apply();
    }

    /**
     * Đã chờ được bao lâu. Khởi động lại máy thì yêu cầu vẫn còn, nhưng chờ lại
     * từ lúc máy bật lên.
     */
    private long daCho() {
        long moc = p.getInt("mkQuenLan", -1) == lanKhoiDong() ? p.getLong("mkQuenLuc", 0L) : 0;
        return SystemClock.elapsedRealtime() - moc;
    }

    /** Đã xin đặt lại, và yêu cầu còn hiệu lực. */
    public boolean dangQuen() {
        return p.getLong("mkQuenLuc", 0L) > 0 && daCho() < CHO_DAT_LAI + HAN_DAT_LAI;
    }

    /** Còn bao lâu nữa mới được đặt lại. 0 = đặt được rồi. Chỉ gọi khi {@link #dangQuen}. */
    public long conChoDatLai() {
        return Math.max(0, CHO_DAT_LAI - daCho());
    }

    /* ---------- băm ---------- */

    private static byte[] bam(String s, byte[] muoi) {
        try {
            PBEKeySpec k = new PBEKeySpec(s.toCharArray(), muoi, VONG_BAM, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(k).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String bamCu(String s) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8")));
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean bangNhau(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(), b.getBytes());
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private static byte[] tuHex(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return b;
    }
}
