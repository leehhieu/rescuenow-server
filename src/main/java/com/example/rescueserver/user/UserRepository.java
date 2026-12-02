package com.example.rescueserver.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByPhone(String phone);

    boolean existsByPhone(String phone);

    boolean existsByEmail(String email);

    /** Tài khoản quản lý của các công ty, kèm công ty (dùng cho danh sách công ty của admin). */
    @Query("select u from User u join fetch u.company where u.company.id in :companyIds")
    List<User> findCompanyAccounts(@Param("companyIds") List<Long> companyIds);

    /**
     * Tìm tài khoản cho admin (UC-41): lọc theo vai trò (tuỳ chọn) và chuỗi {@code pattern} dạng {@code %q%} khớp
     * một phần SĐT hoặc họ tên, không phân biệt hoa thường. Mới nhất trước.
     */
    @Query("""
            select u from User u left join fetch u.company
            where (:role is null or u.role = :role)
              and (:pattern is null or u.phone like :pattern or lower(u.fullName) like :pattern)
            order by u.createdAt desc, u.id desc
            """)
    List<User> search(@Param("role") Role role, @Param("pattern") String pattern, Pageable pageable);
}
