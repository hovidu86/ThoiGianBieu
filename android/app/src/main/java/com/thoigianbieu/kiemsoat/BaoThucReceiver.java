package com.thoigianbieu.kiemsoat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Báo thức nổ: gọi dịch vụ dậy, nó tự soát xem tới việc gì. Chỉ nhận những việc
 * đã biết — báo thức sót lại từ bản cũ (khoá đêm, cảnh báo) phải bị bỏ qua.
 */
public class BaoThucReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String viec = intent.getStringExtra(LenLich.VIEC);
        if (!LenLich.VIEC_NHIP.equals(viec) && !LenLich.VIEC_NQ_HET_HAN.equals(viec)
                && !LenLich.VIEC_HET_NGHI.equals(viec) && !LenLich.VIEC_DAU_KHUNG.equals(viec)) {
            NhatKy.ghi(ctx, "bo-qua-bao-thuc", String.valueOf(viec));
            return;
        }
        DichVuKhoa.goi(ctx, DichVuKhoa.HANH_DONG_CANH_GIU);
    }
}
