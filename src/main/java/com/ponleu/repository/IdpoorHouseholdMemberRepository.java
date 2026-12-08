package com.ponleu.repository;

import com.ponleu.entity.IdpoorHouseholdMember;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface IdpoorHouseholdMemberRepository extends JpaRepository<IdpoorHouseholdMember, Long> {

    @Query("""
            select m from IdpoorHouseholdMember m
            join fetch m.household h
            where m.nationalIdHash = :hash
            order by h.sourceUpdatedAt desc, h.id desc
            """)
    List<IdpoorHouseholdMember> findByNationalIdHash(String hash);
}
