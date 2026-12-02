package com.example.rescueserver.company;

/** Trạng thái công ty (BR-01): PENDING → APPROVED / REJECTED, APPROVED ⇄ SUSPENDED. REJECTED là trạng thái cuối. */
public enum CompanyStatus {
    PENDING, APPROVED, REJECTED, SUSPENDED
}
