package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Giao diện Mực nước: nền nút mức nhanh, nước dâng cao theo số phút dùng. */
public class NutNuoc extends Drawable {

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path vien = new Path(), nuoc = new Path();
    private final float muc, dp;
    private final int nen, mauNuoc, mauNhat, mauVien, mauVienNhat;
    private boolean chon;

    /** @param muc mức nước, từ 0 tới 1 */
    public NutNuoc(Context ctx, float muc) {
        this.muc = muc;
        dp = ctx.getResources().getDisplayMetrics().density;
        nen = KieuGiaoDien.mau(ctx, R.attr.cO);
        mauNuoc = KieuGiaoDien.mau(ctx, R.attr.cGio);
        mauNhat = 0xFFCFE7ED;
        mauVien = KieuGiaoDien.mau(ctx, R.attr.cNhan);
        mauVienNhat = 0xFFBCD5DC;
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] tt) {
        boolean moi = false;
        for (int s : tt) if (s == android.R.attr.state_selected) moi = true;
        if (moi == chon) return false;
        chon = moi;
        invalidateSelf();
        return true;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float r = 20 * dp, y = b.top + b.height() * (1 - muc), n = b.width() / 2f;
        vien.reset();
        vien.addRoundRect(b.left, b.top, b.right, b.bottom, r, r, Path.Direction.CW);
        nuoc.reset();
        nuoc.moveTo(b.left, y);
        nuoc.rQuadTo(n / 2, -7 * dp, n, 0);
        nuoc.rQuadTo(n / 2, 7 * dp, n, 0);
        nuoc.lineTo(b.right, b.bottom);
        nuoc.lineTo(b.left, b.bottom);
        nuoc.close();
        nuoc.op(vien, Path.Op.INTERSECT);
    }

    @Override
    public void draw(Canvas c) {
        but.setStyle(Paint.Style.FILL);
        but.setColor(nen);
        c.drawPath(vien, but);
        but.setColor(chon ? mauNuoc : mauNhat);
        c.drawPath(nuoc, but);
        // Nét vẽ nằm nửa trong nửa ngoài khung, cắt đi để chỉ còn nửa trong.
        c.save();
        c.clipPath(vien);
        but.setStyle(Paint.Style.STROKE);
        but.setStrokeWidth((chon ? 6 : 2) * dp);
        but.setColor(chon ? mauVien : mauVienNhat);
        c.drawPath(vien, but);
        c.restore();
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
