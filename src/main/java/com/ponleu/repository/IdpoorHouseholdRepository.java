package com.ponleu.repository;

import com.ponleu.entity.IdpoorHousehold;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface IdpoorHouseholdRepository extends JpaRepository<IdpoorHousehold, Long> {

    Optional<IdpoorHousehold> findByHouseholdId(String householdId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from IdpoorHousehold h where h.id = :id")
    Optional<IdpoorHousehold> findForUpdate(Long id);
}
