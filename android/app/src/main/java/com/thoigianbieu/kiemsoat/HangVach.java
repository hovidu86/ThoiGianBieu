package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Giao diện Mặt đồng hồ, trong popup: hàng vạch đứng, tắt dần từ phải sang. */
public class HangVach extends View implements HienGio {

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int mauSang, mauToi;
    private int soVach = 60;
    private float phan;

    public HangVach(Context ctx, AttributeSet as) {
        super(ctx, as);
        dp = getResources().getDisplayMetrics().density;
        but.setStrokeCap(Paint.Cap.ROUND);
        mauSang = KieuGiaoDien.mau(ctx, R.attr.cKim);
        mauToi = KieuGiaoDien.mau(ctx, R.attr.cGioTat);
    }

    /** Đếm ngược thì mỗi giây một vạch. */
    public void datSoVach(int n) {
        soVach = Math.max(2, n);
        invalidate();
    }

    @Override
    public void datGio(int tt, float phan) {
        this.phan = Math.max(0, Math.min(1, phan));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        boolean day = soVach >= 60;   // thước 60 vạch: cứ 5 vạch có một vạch dài
        float net = (day ? 4 : soVach > 20 ? 4 : 6) * dp;
        float dau = net / 2, buoc = (getWidth() - net) / (soVach - 1), h = getHeight();
        int con = Math.round(phan * soVach);
        for (int i = 0; i < soVach; i++) {
            boolean sang = i < con;
            but.setColor(sang ? mauSang : mauToi);
            but.setStrokeWidth(sang ? net : (day ? 2 : 3) * dp);
            float x = dau + i * buoc, tren = day && i % 5 != 0 ? h * 0.4f : net / 2;
            c.drawLine(x, tren, x, h - net / 2, but);
        }
    }
}
