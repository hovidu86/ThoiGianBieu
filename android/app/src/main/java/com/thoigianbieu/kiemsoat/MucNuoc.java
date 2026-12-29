package com.thoigianbieu.kiemsoat;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * Giao diện Mực nước: nước rút dần theo thời gian còn lại, mặt nước là hai lớp
 * sóng trôi chậm ngược chiều nhau. Chỉ vẽ lại khi đang hiện trên màn hình, và
 * đứng yên nếu máy tắt hiệu ứng động.
 */
public class MucNuoc extends View implements HienGio {

    /** Khoảng 30 hình mỗi giây là đủ mượt cho sóng trôi chậm. */
    private static final long NHIP_VE = 33;
    private static final long CHU_KY_TRUOC = 9_000, CHU_KY_SAU = 14_000;

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint net = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path truoc = new Path(), sau = new Path();
    private final int mauNuoc, mauSau;
    private final int soSong;
    private final float vachCan, dp;
    private int trangThai = TAT;
    private float phan;
    private boolean canDung = true;

    public MucNuoc(Context ctx, AttributeSet as) {
        super(ctx, as);
        TypedArray a = ctx.obtainStyledAttributes(as, R.styleable.MucNuoc);
        soSong = a.getInt(R.styleable.MucNuoc_soSong, 0);
        vachCan = a.getDimension(R.styleable.MucNuoc_vachCan, 0);
        a.recycle();
        dp = getResources().getDisplayMetrics().density;
        mauNuoc = KieuGiaoDien.mau(ctx, R.attr.cGio);
        mauSau = KieuGiaoDien.mau(ctx, R.attr.cGioNhat);
        net.setStyle(Paint.Style.STROKE);
        net.setStrokeWidth(3 * dp);
        net.setColor(KieuGiaoDien.mau(ctx, R.attr.cGioTat));
        net.setPathEffect(new DashPathEffect(new float[]{8 * dp, 6 * dp}, 0));
    }

    @Override
    public void datGio(int tt, float phan) {
        phan = Math.max(0, Math.min(1, phan));
        if (tt == trangThai && phan == this.phan) return;
        this.trangThai = tt;
        this.phan = phan;
        canDung = true;
        invalidate();
    }

    /** Nằm trong khung cao theo nội dung thì để nội dung quyết định, đừng đòi hết chỗ. */
    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w),
                MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : 0);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ((View) getParent()).setClipToOutline(true);   // cắt theo góc bo của thẻ
    }

    @Override
    protected void onSizeChanged(int w, int h, int wc, int hc) {
        canDung = true;
    }

    private void dungSong() {
        canDung = false;
        float w = getWidth(), h = getHeight();
        int n = soSong > 0 ? soSong : trangThai == SAP ? 5 : trangThai == NGHI ? 1 : 2;
        float cao = (soSong > 0 ? 9 : trangThai == SAP ? 7 : trangThai == NGHI ? 9 : 12) * dp;
        song(truoc, w, h, phan, cao, n);
        song(sau, w, h, phan + 9 * dp / Math.max(1, h), cao, n);
    }

    /** Dài gấp đôi bề rộng để trôi trọn một vòng mà không hở. */
    private static void song(Path p, float w, float h, float muc, float cao, int n) {
        float y = h - muc * h, b = w / n / 2;
        p.reset();
        p.moveTo(0, y);
        for (int i = 0; i < n * 4; i++) p.rQuadTo(b / 2, i % 2 == 0 ? -cao : cao, b, 0);
        p.lineTo(w * 2, h);
        p.lineTo(0, h);
        p.close();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (trangThai == TAT || phan <= 0) {
            if (trangThai == TAT && vachCan > 0) c.drawLine(0, vachCan, getWidth(), vachCan, net);
            return;
        }
        if (canDung) dungSong();
        long luc = SystemClock.uptimeMillis();
        float w = getWidth();
        boolean dong = ValueAnimator.areAnimatorsEnabled();
        ve(c, sau, mauSau, dong ? w * (luc % CHU_KY_SAU) / CHU_KY_SAU - w : -w / 3);
        ve(c, truoc, mauNuoc, dong ? -w * (luc % CHU_KY_TRUOC) / CHU_KY_TRUOC : 0);
        if (dong && isShown()) postInvalidateDelayed(NHIP_VE);
    }

    private void ve(Canvas c, Path p, int mau, float dich) {
        but.setColor(mau);
        c.save();
        c.translate(dich, 0);
        c.drawPath(p, but);
        c.restore();
    }
}
