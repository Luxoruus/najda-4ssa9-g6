package com.najda.patient.repository;

import com.najda.patient.entity.Role;
import com.najda.patient.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    // Email déjà pris par un AUTRE compte (utile pour la modification)
    boolean existsByEmailAndIdNot(String email, Long id);

    List<User> findByRole(Role role);
}
