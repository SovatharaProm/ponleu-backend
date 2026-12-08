package com.ponleu.repository;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    List<UserAccount> findAllByOrderByRoleAscUsernameAsc();

    List<UserAccount> findByRoleOrderByUsernameAsc(Role role);
}
