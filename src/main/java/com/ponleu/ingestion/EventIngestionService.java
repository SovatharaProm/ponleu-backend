package com.ponleu.ingestion;

import com.ponleu.geography.GeographyService;
import com.ponleu.geography.VillageRef;
import com.ponleu.job.JobQueue;
import com.ponleu.job.JobType;
import com.ponleu.source.SourceSystem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestionService {

    private final CamdxTransactionRepository transactions;
    private final VulnerabilityEventRepository events;
    private final GeographyService geography;
    private final JobQueue jobQueue;

    public EventIngestionService(CamdxTransactionRepository transactions, VulnerabilityEventRepository events,
                                 GeographyService geography, JobQueue jobQueue) {
        this.transactions = transactions;
        this.events = events;
        this.geography = geography;
        this.jobQueue = jobQueue;
    }

    @Transactional
    public IngestionResult ingest(SourceSystem source, IngestionChannel channel, String transactionId, String serviceName,
                                  List<ReturneeRecord> records) {
        if (transactions.insertIfAbsent(transactionId, source.getId(), channel.name(), serviceName) == 0) {
            return transactions.findById(transactionId).orElseThrow().replayResult();
        }
        Set<String> knownCommunes = geography.existingCommunes(records.stream().map(ReturneeRecord::reportedCommune).flatMap(Optional::stream).toList());
        Map<String, VillageRef> validVillages = geography.validVillagesByCode(
                records.stream().map(ReturneeRecord::reportedVillage).flatMap(Optional::stream).toList());
        int accepted = 0;
        int duplicates = 0;
        int quarantined = 0;
        for (ReturneeRecord record : records) {
            Optional<String> routedCommune = record.reportedCommune().filter(knownCommunes::contains);
            Optional<QuarantineReason> quarantine = quarantineReason(record, routedCommune);
            Optional<Long> village = routedCommune.flatMap(commune -> record.reportedVillage()
                    .map(validVillages::get)
                    .filter(ref -> ref.communeCode().equals(commune))
                    .map(VillageRef::id));
            List<Long> upserted = events.upsert(source.getId(), record.returneeId(), transactionId, channel.name(),
                    EventType.MIGRANT_RETURN.name(), record.personReference().orElse(null), record.employmentStatus().name(),
                    record.reportedCommune().orElse(null), routedCommune.orElse(null), record.reportedVillage().orElse(null),
                    village.orElse(null), record.returnDate(), record.updatedAt(),
                    (quarantine.isPresent() ? ProcessingStatus.QUARANTINED : ProcessingStatus.RECEIVED).name(),
                    quarantine.map(QuarantineReason::name).orElse(null));
            if (upserted.isEmpty()) {
                duplicates++;
            } else if (quarantine.isPresent()) {
                quarantined++;
            } else {
                accepted++;
                jobQueue.enqueue(JobType.VERIFY_EVENT, upserted.getFirst());
            }
        }
        IngestionResult result = new IngestionResult(transactionId, records.size(), accepted, duplicates, quarantined, false);
        transactions.findById(transactionId).orElseThrow().record(result);
        return result;
    }

    private static Optional<QuarantineReason> quarantineReason(ReturneeRecord record, Optional<String> routedCommune) {
        if (record.personReference().isEmpty()) {
            return Optional.of(QuarantineReason.MISSING_PERSON_REFERENCE);
        }
        if (routedCommune.isEmpty()) {
            return Optional.of(QuarantineReason.UNKNOWN_COMMUNE);
        }
        return Optional.empty();
    }
}
