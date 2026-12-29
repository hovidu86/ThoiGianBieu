package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * Giao diện Mặt đồng hồ: 60 vạch chạy quanh một khung bo góc, bắt đầu từ giữa
 * cạnh trên theo chiều kim đồng hồ. Trạng thái phân biệt bằng dáng vạch: vạch
 * mảnh với kim, vạch dày, chấm tròn, và chỉ còn 12 mốc giờ.
 */
public class MatVach extends View implements HienGio {

    private static final int SO_VACH = 60;

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float bo, le, dai, dp;
    private final int mau, mauToi, mauKim;
    /** Mỗi vạch: điểm trên khung, rồi hướng vào trong. */
    private final float[][] vach = new float[SO_VACH][4];
    private int trangThai = TAT;
    private float phan;

    public MatVach(Context ctx, AttributeSet as) {
        super(ctx, as);
        TypedArray a = ctx.obtainStyledAttributes(as, R.styleable.MatVach);
        dp = getResources().getDisplayMetrics().density;
        bo = a.getDimension(R.styleable.MatVach_bo, 62 * dp);
        le = a.getDimension(R.styleable.MatVach_le, 6 * dp);
        dai = a.getDimension(R.styleable.MatVach_dai, 13 * dp);
        a.recycle();
        but.setStyle(Paint.Style.STROKE);
        but.setStrokeCap(Paint.Cap.ROUND);
        mau = KieuGiaoDien.mau(ctx, R.attr.cGio);
        mauToi = KieuGiaoDien.mau(ctx, R.attr.cGioTat);
        mauKim = KieuGiaoDien.mau(ctx, R.attr.cKim);
    }

    @Override
    public void datGio(int tt, float phan) {
        this.trangThai = tt;
        this.phan = Math.max(0, Math.min(1, phan));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int wc, int hc) {
        float x0 = le, y0 = le, x1 = w - le, y1 = h - le;
        float r = Math.max(0, Math.min(bo, Math.min(x1 - x0, y1 - y0) / 2));
        float a = (x1 - x0) / 2 - r, b = y1 - y0 - 2 * r;
        float q = (float) (r * Math.PI / 2);
        float chuVi = 4 * a + 2 * b + 4 * q;
        for (int i = 0; i < SO_VACH; i++) {
            float d = chuVi * i / SO_VACH;
            float[] v = vach[i];
            if (d < a) dat(v, w / 2f + d, y0, 0, 1);
            else if ((d -= a) < q) goc(v, x1 - r, y0 + r, r, d / r - Math.PI / 2);
            else if ((d -= q) < b) dat(v, x1, y0 + r + d, -1, 0);
            else if ((d -= b) < q) goc(v, x1 - r, y1 - r, r, d / r);
            else if ((d -= q) < 2 * a) dat(v, x1 - r - d, y1, 0, -1);
            else if ((d -= 2 * a) < q) goc(v, x0 + r, y1 - r, r, d / r + Math.PI / 2);
            else if ((d -= q) < b) dat(v, x0, y1 - r - d, 1, 0);
            else if ((d -= b) < q) goc(v, x0 + r, y0 + r, r, d / r + Math.PI);
            else dat(v, x0 + r + (d - q), y0, 0, 1);
        }
    }

    private static void dat(float[] v, float x, float y, float nx, float ny) {
        v[0] = x;
        v[1] = y;
        v[2] = nx;
        v[3] = ny;
    }

    private static void goc(float[] v, float cx, float cy, float r, double t) {
        float cos = (float) Math.cos(t), sin = (float) Math.sin(t);
        dat(v, cx + r * cos, cy + r * sin, -cos, -sin);
    }

    @Override
    protected void onDraw(Canvas c) {
        int con = Math.min(SO_VACH, (int) Math.ceil(phan * SO_VACH - 0.001f));
        for (int i = 0; i < SO_VACH; i++) {
            float l = i % 5 == 0 ? dai * 1.6f : dai;
            boolean sang = i < con, kim = i == con - 1 && trangThai != SAP;
            switch (trangThai) {
                case TAT:
                    if (i % 5 == 0) ve(c, i, 0, l, 3, mauToi);
                    break;
                case NGHI:
                    ve(c, i, dai * 0.7f, 0.1f, kim ? 12 : sang ? 7 : 4, kim ? mauKim : sang ? mau : mauToi);
                    break;
                case SAP:
                    ve(c, i, 0, l, sang ? 6 : 2.5f, sang ? mauKim : mauToi);
                    break;
                default:
                    ve(c, i, 0, kim ? dai * 2.1f : l, kim ? 5 : sang ? 3 : 2.5f,
                            kim ? mauKim : sang ? mau : mauToi);
            }
        }
    }

    private void ve(Canvas c, int i, float tu, float l, float net, int m) {
        float[] v = vach[i];
        but.setStrokeWidth(net * dp);
        but.setColor(m);
        c.drawLine(v[0] + v[2] * tu, v[1] + v[3] * tu,
                v[0] + v[2] * (tu + l), v[1] + v[3] * (tu + l), but);
    }
}
