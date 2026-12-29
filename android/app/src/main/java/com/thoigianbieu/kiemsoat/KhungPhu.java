package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.os.Build;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/**
 * Khung ngoài của lớp phủ kín màn hình. Bắt phím và cử chỉ Quay lại: màn nghỉ
 * thì nuốt, ô mật khẩu thì hiểu là bấm nút Quay lại. Phím Home không chặn được,
 * nhưng bấm Home cũng vô ích vì lớp phủ nằm đè lên cả màn hình chính.
 */
public class KhungPhu extends FrameLayout {

    private final Runnable khiQuayLai;
    private Object banQuayLai;

    public KhungPhu(Context ctx, Runnable khiQuayLai) {
        super(ctx);
        this.khiQuayLai = khiQuayLai;
        // Nền sáng thì biểu tượng thanh trạng thái phải tối, không thì chìm mất.
        TypedValue sang = new TypedValue();
        if (ctx.getTheme().resolveAttribute(android.R.attr.windowLightStatusBar, sang, true) && sang.data != 0) {
            setSystemUiVisibility(SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    /** Android 13–15 và app chưa chuyển hẳn sang cử chỉ mới vẫn gửi phím này. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent su) {
        if (su.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (su.getAction() == KeyEvent.ACTION_UP && !su.isCanceled()) khiQuayLai.run();
            return true;
        }
        return super.dispatchKeyEvent(su);
    }

    /** App nhắm SDK 36 không còn nhận KEYCODE_BACK, phải đăng ký kiểu mới. */
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        OnBackInvokedDispatcher d = findOnBackInvokedDispatcher();
        if (d == null) return;
        OnBackInvokedCallback cb = khiQuayLai::run;
        d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb);
        banQuayLai = cb;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && banQuayLai != null) {
            OnBackInvokedDispatcher d = findOnBackInvokedDispatcher();
            if (d != null) d.unregisterOnBackInvokedCallback((OnBackInvokedCallback) banQuayLai);
            banQuayLai = null;
        }
        super.onDetachedFromWindow();
    }
}
