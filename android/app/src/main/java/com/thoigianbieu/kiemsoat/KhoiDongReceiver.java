package com.thoigianbieu.kiemsoat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Khởi động lại máy hoặc cập nhật app xong thì dựng lại dịch vụ và báo thức. */
public class KhoiDongReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        NhatKy.ghi(ctx, "khoi-dong-lai", String.valueOf(intent.getAction()));
        DonBanCu.chay(ctx);

        CauHinh ch = new CauHinh(ctx);
        if (!ch.ngatQuangBat()) return;
        // Đặt báo thức trước: dựng dịch vụ có hỏng thì nhịp hồi phục vẫn còn.
        LenLich.datNen(ctx, ch);
        DichVuKhoa.goi(ctx, DichVuKhoa.HANH_DONG_CANH_GIU);
    }
}
