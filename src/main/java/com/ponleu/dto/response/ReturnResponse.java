package com.ponleu.dto.response;

import com.ponleu.entity.MlvtReturnee;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import java.time.LocalDate;

public record ReturnResponse(String mlvtRecordId, LocalDate returnDate, String returnFrom, ReturnReason returnReason,
                             EmploymentStatus employmentStatus) {

    public static ReturnResponse of(MlvtReturnee returnee) {
        return new ReturnResponse(returnee.getRecordId(), returnee.getReturnDate(), returnee.getReturnFrom(), returnee.getReturnReason(),
                returnee.getEmploymentStatus());
    }
}
