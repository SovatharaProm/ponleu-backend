package com.ponleu.model;

import com.ponleu.entity.ShockEvent;
import java.util.List;

public record CamdxCase(ShockEvent event, CamdxPerson person, CamdxHousehold household, List<CamdxPerson> members, CamdxCoverage idpoor,
                        CamdxCoverage nssf) {
}
