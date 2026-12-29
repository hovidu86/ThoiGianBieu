package com.thoigianbieu.kiemsoat;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

/** Cặp nút − và + quanh một con số. Giữ nút thì số chạy liên tục. */
public class TangGiam {

    public interface Doi {
        void doi(boolean tang);
    }

    private static final long GIU_NHIP = 110;

    private final TextView so;
    private final View tru, cong;

    public TangGiam(View goc, String ten, Doi doi) {
        ((TextView) goc.findViewById(R.id.ten)).setText(ten);
        so = goc.findViewById(R.id.so);
        tru = goc.findViewById(R.id.nut_tru);
        cong = goc.findViewById(R.id.nut_cong);
        tru.setContentDescription(goc.getContext().getString(R.string.giam, ten.toLowerCase()));
        cong.setContentDescription(goc.getContext().getString(R.string.tang, ten.toLowerCase()));
        gan(tru, false, doi);
        gan(cong, true, doi);
    }

    public void hien(String s, String doc, boolean giamDuoc, boolean tangDuoc) {
        if (!s.contentEquals(so.getText())) so.setText(s);
        so.setContentDescription(doc);
        datNut(tru, giamDuoc);
        datNut(cong, tangDuoc);
    }

    private static void datNut(View v, boolean duoc) {
        v.setEnabled(duoc);
        v.setAlpha(duoc ? 1f : 0.35f);
    }

    private void gan(final View nut, final boolean tang, final Doi doi) {
        final Runnable lap = new Runnable() {
            @Override
            public void run() {
                if (!nut.isEnabled() || !nut.isPressed()) return;
                buoc(nut, tang, doi);
                nut.postDelayed(this, GIU_NHIP);
            }
        };
        nut.setOnClickListener(v -> {
            buoc(v, tang, doi);
            // Trình đọc màn hình đọc số mới sau mỗi lần bấm.
            v.announceForAccessibility(so.getContentDescription());
        });
        nut.setOnLongClickListener(v -> {
            nut.post(lap);
            return true;
        });
        nut.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) nut.removeCallbacks(lap);
            return false;
        });
    }

    private static void buoc(View v, boolean tang, Doi doi) {
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        doi.doi(tang);
    }
}
