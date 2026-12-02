package com.example.rescueserver.company.dto;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;

public record CompanyProfileDto(
        Long id,
        String name,
        String licenseNo,
        String address,
        String phone,
        double lat,
        double lng,
        double serviceRadiusKm,
        CompanyStatus status,
        String statusNote,
        double ratingAvg,
        int ratingCount) {

    public static CompanyProfileDto from(Company c) {
        return new CompanyProfileDto(c.getId(), c.getName(), c.getLicenseNo(), c.getAddress(), c.getPhone(),
                c.getLat(), c.getLng(), c.getServiceRadiusKm(), c.getStatus(), c.getStatusNote(),
                Math.round(c.getRatingAvg() * 10) / 10.0, c.getRatingCount());
    }
}
