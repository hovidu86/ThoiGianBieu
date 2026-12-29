package com.thoigianbieu.kiemsoat;

/** Hình nền của phần thời gian: mỗi giao diện vẽ một kiểu, cùng nhận hai số này. */
public interface HienGio {

    int THUONG = 0;
    /** Sắp phải nghỉ. */
    int SAP = 1;
    int NGHI = 2;
    /** App đang tắt, hoặc chưa tới khung giờ. */
    int TAT = 3;

    /** @param phan phần thời gian còn lại, từ 0 tới 1 */
    void datGio(int trangThai, float phan);
}
