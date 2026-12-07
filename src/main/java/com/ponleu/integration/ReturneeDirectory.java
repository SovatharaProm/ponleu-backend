package com.ponleu.integration;

import java.util.Collection;
import java.util.Map;

public interface ReturneeDirectory {

    Map<String, PersonName> names(Collection<String> returneeIds);
}
