package com.ponleu.repository;

import com.ponleu.entity.OfficerCommune;
import com.ponleu.entity.OfficerCommuneId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OfficerCommuneRepository extends JpaRepository<OfficerCommune, OfficerCommuneId> {

    @Query("select oc.id.communeCode from OfficerCommune oc where oc.id.officerId = :officerId order by oc.id.communeCode")
    List<String> findCommuneCodes(Long officerId);

    @Query("select oc from OfficerCommune oc where oc.id.communeCode in :communeCodes")
    List<OfficerCommune> findInCommunes(Collection<String> communeCodes);

    boolean existsByIdOfficerIdAndIdCommuneCode(Long officerId, String communeCode);
}
