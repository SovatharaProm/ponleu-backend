package com.ponleu.referral;

import com.ponleu.identity.CurrentUser;
import com.ponleu.shared.ApiResponse;
import com.ponleu.shared.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/referrals")
public class ReferralController {

    private final ReferralQueryService referrals;

    public ReferralController(ReferralQueryService referrals) {
        this.referrals = referrals;
    }

    @GetMapping
    public ApiResponse<PageResponse<ReferralViews.Summary>> list(
            CurrentUser user,
            @RequestParam(required = false) ReferralStatus status,
            @RequestParam(required = false) @Pattern(regexp = "^[0-9]{6}$") String communeCode,
            @RequestParam(required = false) @Pattern(regexp = "^[0-9]{4}$") String districtCode,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(referrals.list(user, status, communeCode, districtCode, page, size));
    }

    @GetMapping("/{referralId}")
    public ApiResponse<ReferralViews.Detail> detail(CurrentUser user, @PathVariable Long referralId) {
        return ApiResponse.ok(referrals.detail(user, referralId));
    }
}
