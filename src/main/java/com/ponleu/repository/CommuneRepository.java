package com.ponleu.repository;

import com.ponleu.entity.Commune;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CommuneRepository extends JpaRepository<Commune, String>, JpaSpecificationExecutor<Commune> {

    @Query("select c.code from Commune c where c.code in :codes")
    List<String> findExistingCodes(Collection<String> codes);

    @Query("""
            select c from Commune c
            join fetch c.district d
            join fetch d.province
            where c.code in :codes
            order by c.code
            """)
    List<Commune> findWithLocation(Collection<String> codes);
}
