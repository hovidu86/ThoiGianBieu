package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * Vòng tròn thời gian còn lại, số lớn ở giữa. Chữ co theo đường kính chứ không
 * theo cỡ chữ của máy, để đặt cỡ chữ lớn cũng không tràn khỏi vòng.
 */
public class VongDem extends View {

    private final Paint net = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chu = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF khung = new RectF();

    private float phan;
    private int mau;
    private String so = "", nhanTren = "", nhanDuoi = "";

    public VongDem(Context ctx, AttributeSet as) {
        super(ctx, as);
        net.setStyle(Paint.Style.STROKE);
        net.setStrokeCap(Paint.Cap.ROUND);
        chu.setTextAlign(Paint.Align.CENTER);
        chu.setFontFeatureSettings("tnum");
        mau = ctx.getColor(R.color.xanh);
    }

    /** @param phan phần còn lại, từ 0 tới 1 */
    public void dat(float phan, int mau, String so, String nhanTren, String nhanDuoi) {
        this.phan = Math.max(0, Math.min(1, phan));
        this.mau = mau;
        this.so = so;
        this.nhanTren = nhanTren;
        this.nhanDuoi = nhanDuoi;
        setContentDescription((nhanTren + " " + so + " " + nhanDuoi).trim());
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int a = MeasureSpec.getSize(w), b = MeasureSpec.getSize(h);
        int canh = MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED ? a : Math.min(a, b);
        setMeasuredDimension(canh, canh);
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getWidth(), giua = d / 2;
        float day = d * 0.07f;
        net.setStrokeWidth(day);
        khung.set(day / 2, day / 2, d - day / 2, d - day / 2);
        net.setColor(getContext().getColor(R.color.vong_nen));
        c.drawArc(khung, 0, 360, false, net);
        if (phan > 0) {
            net.setColor(mau);
            c.drawArc(khung, -90, 360 * phan, false, net);
        }

        chu.setTypeface(Typeface.DEFAULT_BOLD);
        chu.setColor(getContext().getColor(R.color.chu));
        chu.setTextSize(d * 0.27f);
        float rong = chu.measureText(so), toiDa = d * 0.74f;
        if (rong > toiDa) chu.setTextSize(chu.getTextSize() * toiDa / rong);
        float day0 = giua + chu.getTextSize() * (nhanTren.isEmpty() ? 0.24f : 0.36f);
        c.drawText(so, giua, day0, chu);
        float coSo = chu.getTextSize();

        chu.setTypeface(Typeface.DEFAULT);
        chu.setTextSize(d * 0.105f);
        if (!nhanTren.isEmpty()) chu.setTextSize(d * 0.075f);
        chu.setColor(getContext().getColor(R.color.chu_mo));
        rong = chu.measureText(nhanDuoi);
        toiDa = d * 0.66f;
        if (rong > toiDa) chu.setTextSize(chu.getTextSize() * toiDa / rong);
        c.drawText(nhanDuoi, giua, day0 + chu.getTextSize() * 1.45f, chu);
        if (!nhanTren.isEmpty()) {
            chu.setTypeface(Typeface.DEFAULT_BOLD);
            chu.setColor(mau);
            c.drawText(nhanTren, giua, day0 - coSo * 0.98f, chu);
        }
    }
}
