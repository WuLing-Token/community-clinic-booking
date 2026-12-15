package com.clinic.appointment.repo;

import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    List<UserAccount> findByRoleOrderByIdAsc(UserRole role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> lockById(@Param("id") Long id);

    @Query("""
            select u from UserAccount u
            where (:role is null or u.role = :role)
              and (:kw is null or u.username like concat('%', :kw, '%')
                   or u.realName like concat('%', :kw, '%')
                   or u.phone like concat('%', :kw, '%'))
            order by u.id asc
            """)
    List<UserAccount> search(@Param("role") UserRole role, @Param("kw") String kw);
}
