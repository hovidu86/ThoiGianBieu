package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;

/** Ba giao diện người dùng chọn được. Thứ tự này đã lưu trong máy, đừng đổi. */
public final class KieuGiaoDien {

    public static final int KHOI_MAU = 0;
    public static final int MAT_DONG_HO = 1;
    public static final int MUC_NUOC = 2;

    public static final int[] THEME = {R.style.GiaoDien_A, R.style.GiaoDien_B, R.style.GiaoDien_C};
    public static final int[] MAN_CHINH = {R.layout.chinh_a, R.layout.chinh_b, R.layout.chinh_c};
    public static final int[] CANH_BAO = {R.layout.canh_bao_a, R.layout.canh_bao_b, R.layout.canh_bao_c};
    public static final int[] DEM_NGUOC = {R.layout.dem_nguoc_a, R.layout.dem_nguoc_b, R.layout.dem_nguoc_c};
    public static final int[] NGHI = {R.layout.nghi_a, R.layout.nghi_b, R.layout.nghi_c};

    private KieuGiaoDien() { }

    /** Dịch vụ nền không có theme riêng, lớp phủ phải dựng trên ngữ cảnh này. */
    public static Context boc(Context ctx, int kieu) {
        return new ContextThemeWrapper(ctx, THEME[kieu]);
    }

    public static Typeface phong(Context ctx, int thuocTinh) {
        TypedValue v = new TypedValue();
        ctx.getTheme().resolveAttribute(thuocTinh, v, true);
        return ctx.getResources().getFont(v.resourceId);
    }

    public static int mau(Context ctx, int thuocTinh) {
        TypedValue v = new TypedValue();
        ctx.getTheme().resolveAttribute(thuocTinh, v, true);
        return v.resourceId != 0 ? ctx.getColor(v.resourceId) : v.data;
    }
}
