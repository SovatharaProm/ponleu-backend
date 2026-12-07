package com.ponleu.referral;

import com.ponleu.geography.CommuneRepository;
import com.ponleu.geography.VillageRepository;
import com.ponleu.identity.UserRepository;
import com.ponleu.ingestion.ProcessingStatus;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.ingestion.VulnerabilityEventService;
import com.ponleu.rules.Decision;
import com.ponleu.verification.CoverageCheck;
import com.ponleu.verification.IdentityMatchStatus;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReferralOrchestrator {

    private static final Set<ReferralStatus> CLOSED = EnumSet.of(ReferralStatus.RESOLVED, ReferralStatus.REJECTED);

    private final ReferralRepository referrals;
    private final ReferralHistoryRepository history;
    private final VulnerabilityEventService events;
    private final CommuneRepository communes;
    private final VillageRepository villages;
    private final UserRepository users;

    public ReferralOrchestrator(ReferralRepository referrals, ReferralHistoryRepository history, VulnerabilityEventService events,
                                CommuneRepository communes, VillageRepository villages, UserRepository users) {
        this.referrals = referrals;
        this.history = history;
        this.events = events;
        this.communes = communes;
        this.villages = villages;
        this.users = users;
    }

    @Transactional
    public void apply(VulnerabilityEvent event, CoverageCheck check, Decision decision) {
        switch (decision) {
            case Decision.NoReferral noReferral -> events.transition(event.getId(), ProcessingStatus.VERIFIED, ProcessingStatus.NO_ACTION);
            case Decision.Refer refer -> refer(event, check, refer);
        }
    }

    private void refer(VulnerabilityEvent event, CoverageCheck check, Decision.Refer decision) {
        String household = check.getIdentityMatch() == IdentityMatchStatus.MATCHED ? check.getHouseholdReference() : null;
        Optional<Referral> existing = household == null ? Optional.empty()
                : referrals.findFirstByHouseholdReferenceAndTypeAndStatusNotIn(household, decision.type(), CLOSED);
        if (existing.isPresent()) {
            Long referralId = existing.get().getId();
            if (events.markReferred(event.getId(), referralId)) {
                history.save(new ReferralHistory(referralId, null, HistoryAction.EVENT_LINKED, null, null,
                        "Linked " + event.getSource().getCode() + " record " + event.getSourceReference() + " from transaction " + event.getTransactionId()));
            }
            return;
        }
        Optional<Long> villageId = Optional.ofNullable(event.getVillageId());
        Optional<Long> officerId = villageId.flatMap(referrals::findLeastLoadedOfficer);
        Referral referral = referrals.saveAndFlush(new Referral(household, communes.getReferenceById(event.getCommuneCode()),
                villageId.map(villages::getReferenceById).orElse(null), officerId.map(users::getReferenceById).orElse(null), decision,
                check.getAssessmentReference(), check.getLastAssessmentDate()));
        history.save(new ReferralHistory(referral.getId(), null, HistoryAction.CREATED, null, ReferralStatus.PENDING_REVIEW,
                decision.ruleId() + " v" + decision.ruleVersion() + ": " + decision.reason()));
        officerId.ifPresent(id -> history.save(new ReferralHistory(referral.getId(), null, HistoryAction.ASSIGNED, null, null,
                "Assigned to the village officer with the fewest open referrals")));
        events.markReferred(event.getId(), referral.getId());
    }
}
