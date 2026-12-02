package com.example.rescueserver.location;

/**
 * 10 điểm mẫu ở Hà Nội dùng làm vị trí giả lập (ADR-006, Plan/01-du-lieu.md mục 5.2). Toạ độ gần đúng.
 * {@link #NOI_BAI} cố ý nằm ngoài bán kính mọi công ty để demo trường hợp "không có đơn vị phù hợp".
 */
public enum PresetLocation {
    HOAN_KIEM("Hồ Hoàn Kiếm, Q. Hoàn Kiếm", 21.0288, 105.8525),
    BACH_KHOA("ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng", 21.0050, 105.8430),
    NGA_TU_SO("Ngã Tư Sở, Q. Đống Đa", 21.0029, 105.8203),
    CAU_GIAY("Công viên Cầu Giấy, Q. Cầu Giấy", 21.0300, 105.7950),
    MY_DINH("SVĐ Mỹ Đình, Q. Nam Từ Liêm", 21.0205, 105.7640),
    HO_TAY("Đường Thanh Niên, Q. Tây Hồ", 21.0450, 105.8380),
    LONG_BIEN("Cầu Chương Dương, Q. Long Biên", 21.0380, 105.8620),
    LINH_DAM("Bán đảo Linh Đàm, Q. Hoàng Mai", 20.9650, 105.8280),
    HA_DONG("Văn Quán, Q. Hà Đông", 20.9780, 105.7900),
    NOI_BAI("Sân bay Nội Bài, H. Sóc Sơn", 21.2187, 105.8042);

    private final String displayName;
    private final double lat;
    private final double lng;

    PresetLocation(String displayName, double lat, double lng) {
        this.displayName = displayName;
        this.lat = lat;
        this.lng = lng;
    }

    public String displayName() {
        return displayName;
    }

    public double lat() {
        return lat;
    }

    public double lng() {
        return lng;
    }
}
