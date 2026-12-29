package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

/**
 * Điều khiển ô mật khẩu ({@code hop_mat_khau.xml}). Dùng chung cho lớp phủ thoát
 * khẩn cấp và cho hộp thoại trong app khi nới lỏng thiết lập.
 */
public class HopMatKhau {

    public final EditText o;
    private final Context ctx;
    private final MatKhau mk;
    private final TextView loi;
    private final Runnable khiDung;
    private Runnable khiGo;

    public HopMatKhau(View goc, String tieuDe, String phu, String nutDung,
                      Runnable khiDung, Runnable khiHuy) {
        this.ctx = goc.getContext();
        this.mk = new MatKhau(ctx);
        this.khiDung = khiDung;
        ((TextView) goc.findViewById(R.id.mk_tieu_de)).setText(tieuDe);
        ((TextView) goc.findViewById(R.id.mk_phu)).setText(phu);
        loi = goc.findViewById(R.id.mk_loi);
        o = goc.findViewById(R.id.mk_o);

        Button dong = goc.findViewById(R.id.mk_dong_y);
        dong.setText(nutDung);
        dong.setOnClickListener(v -> gui());
        goc.findViewById(R.id.mk_huy).setOnClickListener(v -> khiHuy.run());

        gan(o, goc.findViewById(R.id.mk_hien));
        o.setOnEditorActionListener((v, viec, su) -> {
            if (viec != EditorInfo.IME_ACTION_DONE) return false;
            gui();
            return true;
        });
        o.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) {
                loi.setVisibility(View.GONE);
                if (khiGo != null) khiGo.run();
            }
        });
    }

    /** Báo mỗi lần gõ phím, để nơi gọi biết người dùng còn đang gõ. */
    public void khiGoPhim(Runnable r) {
        khiGo = r;
    }

    private void gui() {
        if (khiGo != null) khiGo.run();
        if (o.length() == 0) {
            baoLoi(ctx.getString(R.string.mk_trong));
            return;
        }
        if (mk.conPhaiCho() == 0 && mk.thu(o.getText().toString())) {
            anBanPhim();
            khiDung.run();
            return;
        }
        long cho = mk.conPhaiCho();
        if (cho > 0) {
            baoLoi(ctx.getString(R.string.mk_cho, (cho + 999) / 1000));
        } else {
            baoLoi(ctx.getString(R.string.mk_sai));
            NhatKy.ghi(ctx, "sai-mat-khau", "gõ sai");
        }
        // Giữ chữ đã gõ, bôi đen sẵn: sửa một ký tự hay gõ lại từ đầu đều tiện.
        o.requestFocus();
        o.selectAll();
    }

    private void baoLoi(String s) {
        loi.setText(s);
        loi.setVisibility(View.VISIBLE);
        o.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    }

    public void moBanPhim() {
        o.requestFocus();
        o.postDelayed(() -> {
            InputMethodManager im = ctx.getSystemService(InputMethodManager.class);
            if (im != null) im.showSoftInput(o, InputMethodManager.SHOW_IMPLICIT);
        }, 150);
    }

    public void anBanPhim() {
        InputMethodManager im = ctx.getSystemService(InputMethodManager.class);
        if (im != null) im.hideSoftInputFromWindow(o.getWindowToken(), 0);
    }

    /** Nút Hiện/Ẩn mật khẩu. */
    public static void gan(EditText o, TextView nut) {
        nut.setOnClickListener(v -> {
            boolean dangChe = o.getTransformationMethod() instanceof PasswordTransformationMethod;
            int vt = o.getSelectionEnd();
            o.setTransformationMethod(dangChe ? null : PasswordTransformationMethod.getInstance());
            nut.setText(dangChe ? R.string.mk_an : R.string.mk_hien);
            o.setSelection(Math.max(0, vt));
        });
    }
}
