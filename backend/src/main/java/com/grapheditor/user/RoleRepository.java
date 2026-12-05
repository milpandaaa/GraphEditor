package com.grapheditor.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<AppRole, Integer> {

    Optional<AppRole> findByCode(String code);

    List<AppRole> findAllByOrderByIdAsc();
}
