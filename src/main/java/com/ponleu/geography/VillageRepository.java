package com.ponleu.geography;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VillageRepository extends JpaRepository<Village, Long> {

    @Query("select v from Village v where v.commune.code = :communeCode order by v.code, v.id")
    List<Village> findInCommune(String communeCode);

    @Query("select new com.ponleu.geography.VillageRef(v.id, v.code, v.commune.code) from Village v where v.code in :codes and v.status = :status")
    List<VillageRef> findRefsByCodes(Collection<String> codes, VillageValidationStatus status);

    @Query("select new com.ponleu.geography.VillageRef(v.id, v.code, v.commune.code) from Village v where v.id in :ids")
    List<VillageRef> findRefsByIds(Collection<Long> ids);

    @Query("select v.id from Village v where v.commune.code in :communeCodes")
    List<Long> findIdsInCommunes(Collection<String> communeCodes);

    @Query("""
            select v from Village v
            join fetch v.commune c
            join fetch c.district d
            join fetch d.province
            where v.id in :ids
            order by c.code, v.code, v.id
            """)
    List<Village> findWithLocation(Collection<Long> ids);
}
