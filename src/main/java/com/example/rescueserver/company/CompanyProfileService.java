package com.example.rescueserver.company;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.dto.CompanyProfileDto;
import com.example.rescueserver.company.dto.CompanyProfileUpdateRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-34: công ty xem / sửa hồ sơ của mình (mọi trạng thái công ty đều được). */
@Service
public class CompanyProfileService {

    private final CompanyAccess companyAccess;

    public CompanyProfileService(CompanyAccess companyAccess) {
        this.companyAccess = companyAccess;
    }

    @Transactional(readOnly = true)
    public CompanyProfileDto get(CurrentUser user) {
        return CompanyProfileDto.from(companyAccess.currentCompany(user));
    }

    @Transactional
    public CompanyProfileDto update(CurrentUser user, CompanyProfileUpdateRequest request) {
        Company company = companyAccess.currentCompany(user);
        company.updateProfile(request.name(), request.address(), request.phone(), request.lat(), request.lng(),
                request.serviceRadiusKm());
        return CompanyProfileDto.from(company);
    }
}
