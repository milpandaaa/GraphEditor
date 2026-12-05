package com.grapheditor.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    @Query("select count(account) from AppUser account where account.membership.role.code = :code and account.enabled = true")
    long countEnabledWithRole(@Param("code") String code);

    List<AppUser> findAllByOrderByUsernameAsc();
}
