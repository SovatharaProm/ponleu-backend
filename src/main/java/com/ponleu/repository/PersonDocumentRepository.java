package com.ponleu.repository;

import com.ponleu.entity.PersonDocument;
import com.ponleu.enums.DocumentType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PersonDocumentRepository extends JpaRepository<PersonDocument, Long> {

    Optional<PersonDocument> findByReturneeIdAndType(Long returneeId, DocumentType type);

    @Query("select d.type from PersonDocument d where d.returneeId = :returneeId order by d.type")
    List<DocumentType> findTypes(Long returneeId);
}
