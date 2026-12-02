package com.example.rescueserver.common.domain;

/** Mức khẩn cấp của sự cố (Plan/01-du-lieu.md mục 2). Thứ tự khai báo = thứ tự tăng dần, dùng để so sánh. */
public enum Urgency {
    LOW, MEDIUM, HIGH, CRITICAL;

    public boolean isLowerThan(Urgency other) {
        return compareTo(other) < 0;
    }
}
