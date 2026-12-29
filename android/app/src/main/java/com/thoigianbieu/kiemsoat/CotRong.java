package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Cột nội dung không rộng quá {@code maxWidth}, để máy tính bảng không bị kéo giãn. */
public class CotRong extends LinearLayout {

    private final int toiDa;

    public CotRong(Context ctx, AttributeSet as) {
        super(ctx, as);
        TypedArray a = ctx.obtainStyledAttributes(as, new int[]{android.R.attr.maxWidth});
        toiDa = a.getDimensionPixelSize(0, Integer.MAX_VALUE);
        a.recycle();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int rong = MeasureSpec.getSize(w);
        if (rong > toiDa) w = MeasureSpec.makeMeasureSpec(toiDa, MeasureSpec.getMode(w));
        super.onMeasure(w, h);
    }
}
