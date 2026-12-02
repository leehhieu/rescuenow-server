package com.example.rescueserver.company;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    boolean existsByLicenseNo(String licenseNo);

    List<Company> findByStatusOrderByCreatedAtDesc(CompanyStatus status);

    List<Company> findAllByOrderByCreatedAtDesc();
}
