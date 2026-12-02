package com.example.rescueserver.company.dto;

import com.example.rescueserver.company.CompanyStatus;

public record CompanyRegistrationResponse(Long userId, Long companyId, CompanyStatus companyStatus) {
}
