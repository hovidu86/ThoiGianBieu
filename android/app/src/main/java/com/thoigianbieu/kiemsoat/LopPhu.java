package com.thoigianbieu.kiemsoat;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

/** Dựng và điền nội dung các lớp phủ theo giao diện đang chọn. Không giữ trạng thái. */
final class LopPhu {

    private LopPhu() { }

    static View canhBao(Context ctx, int kieu, String tieuDe, String noi, float phan) {
        View v = LayoutInflater.from(KieuGiaoDien.boc(ctx, kieu)).inflate(KieuGiaoDien.CANH_BAO[kieu], null);
        ((TextView) v.findViewById(R.id.cb_tieu_de)).setText(tieuDe);
        ((TextView) v.findViewById(R.id.cb_noi)).setText(noi);
        datGio(v, HienGio.SAP, phan);
        return v;
    }

    static View demNguoc(Context ctx, int kieu, int tongGiay) {
        View v = LayoutInflater.from(KieuGiaoDien.boc(ctx, kieu)).inflate(KieuGiaoDien.DEM_NGUOC[kieu], null);
        View nen = v.findViewById(R.id.nen_gio);
        if (nen instanceof HangVach) ((HangVach) nen).datSoVach(tongGiay);
        return v;
    }

    static void veDemNguoc(View v, int giay, int tongGiay) {
        SoLon so = v.findViewById(R.id.so_gio);
        so.dat(String.valueOf(giay));
        so.setContentDescription(String.valueOf(giay));
        datGio(v, HienGio.SAP, giay / (float) Math.max(1, tongGiay));
    }

    /** @param cha khung ngoài, phải dựng trên ngữ cảnh đã bọc theme */
    static void nghi(ViewGroup cha, int kieu, String nhac) {
        LayoutInflater.from(cha.getContext()).inflate(KieuGiaoDien.NGHI[kieu], cha, true);
        ((TextView) cha.findViewById(R.id.nghi_nhac)).setText(nhac);
    }

    static void veNghi(View v, float phan, String so, String luc) {
        SoLon s = v.findViewById(R.id.so_gio);
        s.dat(so);
        s.setContentDescription(so);
        TextView l = v.findViewById(R.id.nghi_luc);
        if (!luc.contentEquals(l.getText())) l.setText(luc);
        datGio(v, HienGio.NGHI, phan);
    }

    /** Hình nền thời gian, và thanh tiến độ nếu giao diện đó có. */
    static void datGio(View goc, int trangThai, float phan) {
        for (int id : new int[]{R.id.nen_gio, R.id.thanh}) {
            View v = goc.findViewById(id);
            if (v instanceof HienGio) ((HienGio) v).datGio(trangThai, phan);
        }
    }

    /** Chữ kèm mũi tên thoát ra, cả cụm nằm giữa nút. */
    static void datNutThoat(Button nut) {
        String chu = nut.getContext().getString(R.string.thoat_khan_cap);
        Drawable d = nut.getContext().getDrawable(R.drawable.dau_thoat).mutate();
        d.setTint(nut.getCurrentTextColor());
        int co = Math.round(nut.getTextSize() * 1.2f);
        d.setBounds(0, 0, co, co);
        SpannableString s = new SpannableString("  " + chu);
        s.setSpan(new HinhGiua(d), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        nut.setText(s);
        nut.setContentDescription(chu);
    }

    /** Hết lượt: nút xám, không bấm được, nói rõ bao giờ có lại. */
    static void khoaNutThoat(Button nut) {
        Context ctx = nut.getContext();
        android.util.TypedValue v = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(R.attr.nenKhoa, v, true);
        nut.setEnabled(false);
        nut.setText(R.string.het_luot);
        nut.setContentDescription(null);
        nut.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nut.setBackgroundResource(v.resourceId);
        nut.setTextColor(KieuGiaoDien.mau(ctx, R.attr.cKhoaChu));
    }

    /** ImageSpan canh giữa dòng chữ. ALIGN_CENTER có sẵn chỉ từ Android 10. */
    private static final class HinhGiua extends ImageSpan {
        HinhGiua(Drawable d) {
            super(d);
        }

        @Override
        public void draw(android.graphics.Canvas c, CharSequence t, int a, int b, float x,
                         int tren, int day, int duoi, android.graphics.Paint p) {
            android.graphics.Paint.FontMetricsInt f = p.getFontMetricsInt();
            Drawable d = getDrawable();
            c.save();
            c.translate(x, day + (f.ascent + f.descent) / 2f - d.getBounds().height() / 2f);
            d.draw(c);
            c.restore();
        }

        @Override
        public int getSize(android.graphics.Paint p, CharSequence t, int a, int b,
                           android.graphics.Paint.FontMetricsInt f) {
            return getDrawable().getBounds().width();
        }
    }
}
