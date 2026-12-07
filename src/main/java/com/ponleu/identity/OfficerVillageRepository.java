package com.ponleu.identity;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OfficerVillageRepository extends JpaRepository<OfficerVillage, OfficerVillageId> {

    @Query("select ov from OfficerVillage ov where ov.id.officerId = :officerId")
    List<OfficerVillage> findByOfficer(Long officerId);

    @Query("select ov from OfficerVillage ov where ov.communeCode = :communeCode")
    List<OfficerVillage> findInCommune(String communeCode);

    @Query("select ov from OfficerVillage ov where ov.id.officerId = :officerId and ov.communeCode = :communeCode")
    List<OfficerVillage> findByOfficerInCommune(Long officerId, String communeCode);
}
