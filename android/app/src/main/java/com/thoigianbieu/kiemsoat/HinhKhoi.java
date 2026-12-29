package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Giao diện Khối màu: mỗi trạng thái một hình (bánh quy, sao nổ, hoa bốn cánh,
 * vuông tròn góc), kèm biểu tượng ở giữa hoặc chứa số bên trong. Con của nó nằm
 * gọn trong phần ruột của hình.
 */
public class HinhKhoi extends FrameLayout implements HienGio {

    private static final int[] BIEU_TUONG =
            {R.drawable.tt_thuong, R.drawable.tt_sap, R.drawable.tt_nghi, R.drawable.tt_tat};
    private static final int SO_DIEM = 360;
    /** Bề rộng dành cho con, so với đường kính. */
    private static final float RUOT = 0.72f;

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hinh = new Path();
    private final boolean coBieuTuong;
    private final int mau, mauTat, mauTrong;
    private Drawable bieuTuong;
    private int trangThai = -1;

    public HinhKhoi(Context ctx, AttributeSet as) {
        super(ctx, as);
        setWillNotDraw(false);
        TypedArray a = ctx.obtainStyledAttributes(as, R.styleable.HinhKhoi);
        coBieuTuong = a.getBoolean(R.styleable.HinhKhoi_coBieuTuong, false);
        a.recycle();
        // Bản tối thì hình sáng trên nền tối, bản sáng thì ngược lại.
        mau = KieuGiaoDien.mau(ctx, R.attr.cGio);
        mauTat = KieuGiaoDien.mau(ctx, R.attr.cGioTat);
        mauTrong = KieuGiaoDien.mau(ctx, R.attr.cKim);
        datGio(NGHI, 0);
    }

    @Override
    public void datGio(int tt, float phan) {
        if (tt == trangThai) return;
        trangThai = tt;
        if (coBieuTuong) {
            bieuTuong = getContext().getDrawable(BIEU_TUONG[tt]).mutate();
            bieuTuong.setTint(tt == TAT ? KieuGiaoDien.mau(getContext(), R.attr.cKhoiTat) : mauTrong);
        }
        dungHinh();
        invalidate();
    }

    private int duongKinh() {
        return Math.min(getMeasuredWidth(), getMeasuredHeight());
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(getDefaultSize(0, w), getDefaultSize(0, h));
        int ruot = Math.round(duongKinh() * RUOT);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(ruot, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ruot, MeasureSpec.AT_MOST));
        }
    }

    @Override
    protected void onLayout(boolean doi, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            int x = (r - l - v.getMeasuredWidth()) / 2, y = (b - t - v.getMeasuredHeight()) / 2;
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int wc, int hc) {
        dungHinh();
    }

    /** Bán kính theo góc, tính trên hình cạnh 100. */
    private static double banKinh(int tt, double t) {
        switch (tt) {
            case THUONG: return 46 + 3.6 * Math.cos(9 * t);
            case SAP:    return 40 + 9 * Math.abs((8 * t / Math.PI) % 2 - 1);
            case NGHI:   return 43 + 6 * Math.cos(4 * t);
            default:     return 43 / Math.pow(Math.pow(Math.abs(Math.cos(t)), 5)
                                 + Math.pow(Math.abs(Math.sin(t)), 5), 0.2);
        }
    }

    private void dungHinh() {
        hinh.reset();
        float d = Math.min(getWidth(), getHeight());
        if (d <= 0) return;
        for (int i = 0; i < SO_DIEM; i++) {
            double t = 2 * Math.PI * i / SO_DIEM, r = banKinh(trangThai, t) / 100 * d;
            float x = (float) (getWidth() / 2.0 + r * Math.sin(t));
            float y = (float) (getHeight() / 2.0 - r * Math.cos(t));
            if (i == 0) hinh.moveTo(x, y);
            else hinh.lineTo(x, y);
        }
        hinh.close();
    }

    @Override
    protected void onDraw(Canvas c) {
        but.setColor(trangThai == TAT ? mauTat : mau);
        c.drawPath(hinh, but);
        if (bieuTuong == null) return;
        int co = Math.round(Math.min(getWidth(), getHeight()) * 0.42f);
        int x = (getWidth() - co) / 2, y = (getHeight() - co) / 2;
        bieuTuong.setBounds(x, y, x + co, y + co);
        bieuTuong.draw(c);
    }
}
