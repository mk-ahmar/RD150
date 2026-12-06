package com.rd150.webapp.repository;

import com.rd150.webapp.model.UserAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    List<UserAccount> findTop12ByUsernameContainingIgnoreCaseAndIdNotAndUsernameIsNotNullOrderByUsernameAsc(
        String query,
        Long excludedUserId
    );
}
