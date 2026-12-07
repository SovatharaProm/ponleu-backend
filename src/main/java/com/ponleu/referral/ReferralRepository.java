package com.ponleu.referral;

import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReferralRepository extends JpaRepository<Referral, Long> {

    String FETCH_LOCATION = """
            select r from Referral r
            join fetch r.commune c
            join fetch c.district d
            join fetch d.province
            left join fetch r.village v
            left join fetch r.assignedOfficer
            """;

    String COUNT_LOCATION = """
            select count(r) from Referral r
            join r.commune c
            join c.district d
            left join r.village v
            """;

    String FILTERS = """
            where (:status is null or r.status = :status)
              and (:communeCode is null or c.code = :communeCode)
              and (:districtCode is null or d.code = :districtCode)
            """;

    String SCOPE = " and (v.id in :villageIds or (v is null and c.code in :communeCodes))";

    @Query(value = FETCH_LOCATION + FILTERS, countQuery = COUNT_LOCATION + FILTERS)
    Page<Referral> search(ReferralStatus status, String communeCode, String districtCode, Pageable pageable);

    @Query(value = FETCH_LOCATION + FILTERS + SCOPE, countQuery = COUNT_LOCATION + FILTERS + SCOPE)
    Page<Referral> searchWithin(Collection<Long> villageIds, Collection<String> communeCodes, ReferralStatus status, String communeCode,
                                String districtCode, Pageable pageable);

    @Query(FETCH_LOCATION + " where r.id = :id")
    Optional<Referral> findWithLocation(Long id);

    Optional<Referral> findFirstByHouseholdReferenceAndTypeAndStatusNotIn(String householdReference, ReferralType type,
                                                                          Collection<ReferralStatus> closedStatuses);

    @Query(nativeQuery = true, value = """
            SELECT ov.officer_id
            FROM officer_villages ov
            JOIN users u ON u.user_id = ov.officer_id AND u.is_active
            LEFT JOIN referrals r ON r.assigned_officer_id = ov.officer_id AND r.status NOT IN ('RESOLVED', 'REJECTED')
            WHERE ov.village_id = :villageId
            GROUP BY ov.officer_id, ov.assigned_at
            ORDER BY count(r.referral_id), ov.assigned_at
            LIMIT 1
            """)
    Optional<Long> findLeastLoadedOfficer(Long villageId);
}
