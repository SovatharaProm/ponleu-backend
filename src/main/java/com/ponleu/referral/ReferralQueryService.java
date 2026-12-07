package com.ponleu.referral;

import com.ponleu.audit.AccessAuditLog;
import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.identity.CurrentUser;
import com.ponleu.identity.OfficerScope;
import com.ponleu.identity.OfficerScopeService;
import com.ponleu.identity.Permission;
import com.ponleu.identity.UserAccount;
import com.ponleu.identity.UserRepository;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.ingestion.VulnerabilityEventService;
import com.ponleu.integration.PersonName;
import com.ponleu.integration.ReturneeDirectory;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ErrorCode;
import com.ponleu.shared.PageResponse;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReferralQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("referralNumber"));

    private final ReferralRepository referrals;
    private final ReferralHistoryRepository history;
    private final VulnerabilityEventService events;
    private final OfficerScopeService officerScope;
    private final UserRepository users;
    private final ReturneeDirectory returnees;
    private final AccessAuditLog audit;

    public ReferralQueryService(ReferralRepository referrals, ReferralHistoryRepository history, VulnerabilityEventService events,
                                OfficerScopeService officerScope, UserRepository users, ReturneeDirectory returnees, AccessAuditLog audit) {
        this.referrals = referrals;
        this.history = history;
        this.events = events;
        this.officerScope = officerScope;
        this.users = users;
        this.returnees = returnees;
        this.audit = audit;
    }

    public PageResponse<ReferralViews.Summary> list(CurrentUser user, ReferralStatus status, String communeCode, String districtCode,
                                                    int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Referral> result;
        if (user.can(Permission.REFERRAL_VIEW_ALL)) {
            result = referrals.search(status, communeCode, districtCode, pageRequest);
        } else {
            OfficerScope scope = officerScope.scope(user.id());
            if (communeCode != null && !scope.communeCodes().contains(communeCode)) {
                audit.record(user.id(), AuditAction.LIST, AuditResource.REFERRAL, null, communeCode, AuditOutcome.DENIED);
                throw new ApiException(ErrorCode.LOCATION_OUT_OF_SCOPE);
            }
            result = scope.isEmpty() ? Page.empty(pageRequest)
                    : referrals.searchWithin(scope.villageIds(), scope.communeCodes(), status, communeCode, districtCode, pageRequest);
        }
        audit.record(user.id(), AuditAction.LIST, AuditResource.REFERRAL, null, communeCode, AuditOutcome.ALLOWED);
        boolean reveal = user.can(Permission.PERSON_DATA_VIEW);
        return new PageResponse<>(result.getContent().stream().map(referral -> ReferralViews.Summary.of(referral, reveal)).toList(),
                page, size, result.getTotalElements());
    }

    public ReferralViews.Detail detail(CurrentUser user, Long referralId) {
        Referral referral = referrals.findWithLocation(referralId).orElseThrow(() -> new ApiException(ErrorCode.REFERRAL_NOT_FOUND));
        String communeCode = referral.getCommune().getCode();
        Long villageId = referral.getVillage() == null ? null : referral.getVillage().getId();
        if (!user.can(Permission.REFERRAL_VIEW_ALL) && !officerScope.scope(user.id()).covers(communeCode, villageId)) {
            audit.record(user.id(), AuditAction.VIEW, AuditResource.REFERRAL, referralId.toString(), communeCode, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.REFERRAL_NOT_FOUND);
        }
        audit.record(user.id(), AuditAction.VIEW, AuditResource.REFERRAL, referralId.toString(), communeCode, AuditOutcome.ALLOWED);
        List<ReferralHistory> entries = history.findByReferralIdOrderByCreatedAtAsc(referralId);
        Map<Long, UserAccount> performers = users.findAllById(entries.stream().map(ReferralHistory::getPerformedBy).filter(Objects::nonNull).distinct().toList())
                .stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        boolean reveal = user.can(Permission.PERSON_DATA_VIEW);
        List<VulnerabilityEvent> linked = events.forReferral(referralId);
        Map<String, PersonName> names = returnees.names(linked.stream().map(VulnerabilityEvent::getSourceReference).toList());
        return ReferralViews.Detail.of(referral, reveal,
                linked.stream().map(event -> ReferralViews.LinkedEvent.of(event, names.get(event.getSourceReference()), reveal)).toList(),
                entries.stream().map(entry -> ReferralViews.HistoryEntry.of(entry, performers.get(entry.getPerformedBy()))).toList());
    }
}
