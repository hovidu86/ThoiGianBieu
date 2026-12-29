package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;

/**
 * Số thời gian cỡ lớn. Tự co lại cho vừa chỗ được cấp, để "174:24" hay màn hình
 * hẹp cũng không tràn. Cỡ chữ tính bằng dp nên không phụ thuộc cỡ chữ của máy.
 */
public class SoLon extends View {

    private static final Rect KHUNG = new Rect();

    private final Paint but = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float coToiDa;
    private final int canh;
    private String so = "";

    public SoLon(Context ctx, AttributeSet as) {
        super(ctx, as);
        TypedArray a = ctx.obtainStyledAttributes(as, R.styleable.SoLon);
        coToiDa = a.getDimension(R.styleable.SoLon_android_textSize, 48);
        but.setColor(a.getColor(R.styleable.SoLon_android_textColor, 0xFF000000));
        canh = a.getInt(R.styleable.SoLon_android_gravity, Gravity.CENTER);
        Typeface phong = a.getFont(R.styleable.SoLon_android_fontFamily);
        a.recycle();
        if (phong != null) but.setTypeface(phong);
        but.setFontFeatureSettings("tnum");
        but.setLetterSpacing(-0.02f);
    }

    public void dat(String s) {
        if (s.equals(so)) return;
        boolean doiDoDai = s.length() != so.length();
        so = s;
        if (doiDoDai) requestLayout();   // cỡ chữ đổi theo, chiều cao cũng đổi
        invalidate();
    }

    public void datMau(int mau) {
        if (but.getColor() == mau) return;
        but.setColor(mau);
        invalidate();
    }

    /** Cỡ chữ lớn nhất mà số còn nằm gọn trong bề rộng này. */
    private float coVua(float rong) {
        // Dấu gạch khi chưa tới giờ: để cỡ đầy đủ thì trông như một thanh lạ.
        float co = "—".equals(so) ? coToiDa * 0.55f : coToiDa;
        if (so.isEmpty() || rong <= 0) return co;
        but.setTextSize(co);
        return Math.min(co, co * rong / but.measureText(so));
    }

    /** Cao vừa bằng nét số, không thừa khoảng trống phía trên và dưới. */
    @Override
    protected void onMeasure(int w, int h) {
        int cao = MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h)
                : Math.round(Math.max(coVua(MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight()),
                        coToiDa * 0.5f) * 0.78f) + getPaddingTop() + getPaddingBottom();
        if (MeasureSpec.getMode(h) == MeasureSpec.AT_MOST) cao = Math.min(cao, MeasureSpec.getSize(h));
        int rong = MeasureSpec.getSize(w);
        if (MeasureSpec.getMode(w) != MeasureSpec.EXACTLY) {
            but.setTextSize(coVua(rong - getPaddingLeft() - getPaddingRight()));
            rong = Math.min(rong, (int) Math.ceil(but.measureText(so)) + getPaddingLeft() + getPaddingRight());
        }
        setMeasuredDimension(rong, cao);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (so.isEmpty()) return;
        float rong = getWidth() - getPaddingLeft() - getPaddingRight();
        float cao = getHeight() - getPaddingTop() - getPaddingBottom();
        if (rong <= 0 || cao <= 0) return;
        but.setTextSize(Math.min(coVua(rong), cao / 0.74f));

        but.getTextBounds("0", 0, 1, KHUNG);
        float day = getPaddingTop() + cao / 2 + KHUNG.height() / 2f;
        float dai = but.measureText(so);
        boolean trai = (canh & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT
                || (canh & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == Gravity.START;
        c.drawText(so, getPaddingLeft() + (trai ? 0 : (rong - dai) / 2), day, but);
    }
}
