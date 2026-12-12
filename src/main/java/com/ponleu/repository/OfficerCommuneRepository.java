package com.ponleu.repository;

import com.ponleu.entity.OfficerCommune;
import com.ponleu.entity.OfficerCommuneId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OfficerCommuneRepository extends JpaRepository<OfficerCommune, OfficerCommuneId> {

    @Query("select oc.id.communeCode from OfficerCommune oc where oc.id.officerId = :officerId and oc.revokedAt is null order by oc.id.communeCode")
    List<String> findCommuneCodes(Long officerId);

    @Query("select oc from OfficerCommune oc where oc.id.communeCode in :communeCodes and oc.revokedAt is null")
    List<OfficerCommune> findInCommunes(Collection<String> communeCodes);

    @Query("select count(oc) > 0 from OfficerCommune oc where oc.id.officerId = :officerId and oc.id.communeCode = :communeCode and oc.revokedAt is null")
    boolean covers(Long officerId, String communeCode);
}
