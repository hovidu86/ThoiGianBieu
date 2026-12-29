package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Giao diện Khối màu: thanh bo tròn, ngắn dần theo thời gian còn lại. */
public class ThanhTien extends View implements HienGio {

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int mau, mauRay, mauRayTat;
    private float phan;
    private int trangThai;

    public ThanhTien(Context ctx, AttributeSet as) {
        super(ctx, as);
        mau = KieuGiaoDien.mau(ctx, R.attr.cGio);
        mauRay = KieuGiaoDien.mau(ctx, R.attr.cGioNhat);
        mauRayTat = KieuGiaoDien.mau(ctx, R.attr.cKhoiOTat);
    }

    @Override
    public void datGio(int tt, float phan) {
        this.trangThai = tt;
        this.phan = Math.max(0, Math.min(1, phan));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight(), w = getWidth();
        but.setColor(trangThai == TAT ? mauRayTat : mauRay);
        c.drawRoundRect(0, 0, w, h, h / 2, h / 2, but);
        if (phan <= 0) return;
        but.setColor(mau);
        c.drawRoundRect(0, 0, Math.max(h, w * phan), h, h / 2, h / 2, but);
    }
}
