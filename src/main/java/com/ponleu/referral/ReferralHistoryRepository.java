package com.ponleu.referral;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferralHistoryRepository extends JpaRepository<ReferralHistory, Long> {

    List<ReferralHistory> findByReferralIdOrderByCreatedAtAsc(Long referralId);
}
