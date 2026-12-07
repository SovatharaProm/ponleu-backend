package com.ponleu.referral;

import com.ponleu.geography.CommuneLocation;
import com.ponleu.geography.Village;
import com.ponleu.geography.VillageArea;
import com.ponleu.identity.OfficerSummary;
import com.ponleu.identity.UserAccount;
import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.ingestion.EventType;
import com.ponleu.ingestion.IngestionChannel;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.integration.PersonName;
import com.ponleu.shared.Masking;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class ReferralViews {

    private ReferralViews() {
    }

    static OfficerSummary officer(UserAccount account) {
        return account == null ? null : OfficerSummary.of(account);
    }

    static VillageArea villageArea(Village village) {
        return village == null ? null : village.toArea();
    }

    static String reference(String value, boolean reveal) {
        return reveal ? value : Masking.mask(value);
    }

    public record Summary(
            Long id,
            String referralNumber,
            ReferralType type,
            Priority priority,
            ReferralStatus status,
            String householdReference,
            CommuneLocation location,
            VillageArea village,
            OfficerSummary assignedOfficer,
            OffsetDateTime createdAt) {

        static Summary of(Referral referral, boolean reveal) {
            return new Summary(referral.getId(), referral.getReferralNumber(), referral.getType(), referral.getPriority(),
                    referral.getStatus(), reference(referral.getHouseholdReference(), reveal), CommuneLocation.of(referral.getCommune()),
                    villageArea(referral.getVillage()), officer(referral.getAssignedOfficer()), referral.getCreatedAt());
        }
    }

    public record Detail(
            Long id,
            String referralNumber,
            ReferralType type,
            Priority priority,
            ReferralStatus status,
            String householdReference,
            CommuneLocation location,
            VillageArea village,
            OfficerSummary assignedOfficer,
            String reason,
            String recommendedAction,
            String ruleId,
            int ruleVersion,
            String baselineAssessmentReference,
            LocalDate baselineAssessmentDate,
            ResolutionReason resolutionReason,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime resolvedAt,
            boolean personDataMasked,
            List<LinkedEvent> events,
            List<HistoryEntry> history) {

        static Detail of(Referral referral, boolean reveal, List<LinkedEvent> events, List<HistoryEntry> history) {
            return new Detail(referral.getId(), referral.getReferralNumber(), referral.getType(), referral.getPriority(),
                    referral.getStatus(), reference(referral.getHouseholdReference(), reveal), CommuneLocation.of(referral.getCommune()),
                    villageArea(referral.getVillage()), officer(referral.getAssignedOfficer()), referral.getReason(), referral.getRecommendedAction(),
                    referral.getRuleId(), referral.getRuleVersion(), referral.getBaselineAssessmentReference(),
                    referral.getBaselineAssessmentDate(), referral.getResolutionReason(), referral.getCreatedAt(), referral.getUpdatedAt(),
                    referral.getResolvedAt(), !reveal, events, history);
        }
    }

    public record LinkedEvent(
            String sourceCode,
            String sourceReference,
            String transactionId,
            IngestionChannel channel,
            EventType type,
            EmploymentStatus employmentStatus,
            LocalDate eventDate,
            String personReference,
            String personNameEn,
            String personNameKh) {

        static LinkedEvent of(VulnerabilityEvent event, PersonName name, boolean reveal) {
            String nameEn = name == null ? null : name.nameEn();
            String nameKh = name == null ? null : name.nameKh();
            return new LinkedEvent(event.getSource().getCode(), event.getSourceReference(), event.getTransactionId(), event.getChannel(),
                    event.getType(), event.getEmploymentStatus(), event.getEventDate(), reference(event.getPersonReference(), reveal),
                    reveal ? nameEn : Masking.maskName(nameEn), reveal ? nameKh : Masking.maskName(nameKh));
        }
    }

    public record HistoryEntry(HistoryAction action, ReferralStatus previousStatus, ReferralStatus newStatus, String remarks,
                               OfficerSummary performedBy, OffsetDateTime createdAt) {

        static HistoryEntry of(ReferralHistory entry, UserAccount performer) {
            return new HistoryEntry(entry.getAction(), entry.getPreviousStatus(), entry.getNewStatus(), entry.getRemarks(),
                    officer(performer), entry.getCreatedAt());
        }
    }
}
