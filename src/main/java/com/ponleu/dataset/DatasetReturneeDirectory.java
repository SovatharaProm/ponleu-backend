package com.ponleu.dataset;

import com.ponleu.integration.PersonName;
import com.ponleu.integration.ReturneeDirectory;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class DatasetReturneeDirectory implements ReturneeDirectory {

    private final MlvtReturneeRepository returnees;

    public DatasetReturneeDirectory(MlvtReturneeRepository returnees) {
        this.returnees = returnees;
    }

    @Override
    public Map<String, PersonName> names(Collection<String> returneeIds) {
        if (returneeIds.isEmpty()) {
            return Map.of();
        }
        return returnees.findAllById(Set.copyOf(returneeIds)).stream()
                .collect(Collectors.toMap(MlvtReturnee::getReturneeId, MlvtReturnee::name));
    }
}
