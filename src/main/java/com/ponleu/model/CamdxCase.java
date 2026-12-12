package com.ponleu.model;

import java.util.List;

public record CamdxCase(CamdxShockEvent event, CamdxPerson person, CamdxHousehold household, List<CamdxPerson> members,
                          CamdxCoverage idpoor) {
}
