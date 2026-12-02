package com.example.rescueserver.request;

/**
 * Nhóm danh sách yêu cầu của công ty (UC-21): {@code PENDING} chờ nhận, {@code ACTIVE} = ACCEPTED + IN_PROGRESS,
 * {@code DONE} = COMPLETED / CANCELLED / EXPIRED.
 */
public enum RequestGroup {
    PENDING, ACTIVE, DONE
}
