package com.ponleu.service;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.entity.Commune;
import com.ponleu.entity.Image;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.PersonDocument;
import com.ponleu.entity.Village;
import com.ponleu.enums.DocumentType;
import com.ponleu.enums.IntakeOutcome;
import com.ponleu.enums.JobType;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.model.DecodedImage;
import com.ponleu.model.ReturneeData;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.PersonDocumentRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.util.Hashing;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ReturneeIntakeService {

    private final MlvtReturneeRepository returnees;
    private final PersonDocumentRepository documents;
    private final TaskRepository tasks;
    private final GeographyService geography;
    private final PersonalDataProtector protector;
    private final ImageStore imageStore;
    private final AdvisoryLock locks;
    private final JobQueue jobs;
    private final TaskActivityLog activities;
    private final Clock clock;

    public ReturneeIntakeService(MlvtReturneeRepository returnees, PersonDocumentRepository documents, TaskRepository tasks,
                                 GeographyService geography, PersonalDataProtector protector, ImageStore imageStore, AdvisoryLock locks,
                                 JobQueue jobs, TaskActivityLog activities, Clock clock) {
        this.returnees = returnees;
        this.documents = documents;
        this.tasks = tasks;
        this.geography = geography;
        this.protector = protector;
        this.imageStore = imageStore;
        this.locks = locks;
        this.jobs = jobs;
        this.activities = activities;
        this.clock = clock;
    }

    public IntakeOutcome accept(String transactionId, MlvtRecord record, List<DecodedImage> images, boolean firstInPush) {
        locks.acquire("mlvt-record:" + record.recordId());
        ReturneeData data = toData(transactionId, record, images);
        Optional<MlvtReturnee> existing = returnees.findByRecordId(record.recordId());
        if (existing.isEmpty()) {
            MlvtReturnee created = returnees.saveAndFlush(new MlvtReturnee(data));
            storeDocuments(created.getId(), images);
            jobs.enqueue(JobType.MATCH_RETURNEE, created.getId());
            return IntakeOutcome.CREATED;
        }
        MlvtReturnee returnee = existing.get();
        if (returnee.getContentHash().equals(data.contentHash())) {
            if (firstInPush) {
                tasks.findLatestLinkedTo(returnee.getId()).ifPresent(task -> activities.record(task, TaskActivityAction.RECEIVED_AGAIN,
                        "Received again from MLVT in " + transactionId + " with no changes", null));
            }
            return IntakeOutcome.UNCHANGED;
        }
        if (data.sourceUpdatedAt().isBefore(returnee.getSourceUpdatedAt())) {
            return IntakeOutcome.OUTDATED;
        }
        returnee.update(data);
        returnee.addPendingChanges(storeDocuments(returnee.getId(), images));
        jobs.enqueue(JobType.MATCH_RETURNEE, returnee.getId());
        return IntakeOutcome.UPDATED;
    }

    private ReturneeData toData(String transactionId, MlvtRecord record, List<DecodedImage> images) {
        AddressPayload address = record.address() == null ? new AddressPayload(null, null, null, null, null) : record.address();
        Commune commune = geography.commune(address.communeCode()).orElse(null);
        Village village = geography.village(address.villageCode(), commune).orElse(null);
        String nationalId = blankToNull(record.nationalId());
        List<Object> hashed = new ArrayList<>(List.<Object>of(record.recordId(), String.valueOf(nationalId), record.fullNameKh(), record.fullNameEn(),
                record.sex(), String.valueOf(record.dateOfBirth()), String.valueOf(record.phone()), record.returnDate(), String.valueOf(record.returnFrom()),
                String.valueOf(record.returnReason()), String.valueOf(record.employmentStatus()), String.valueOf(address.provinceCode()), String.valueOf(address.districtCode()),
                String.valueOf(address.communeCode()), String.valueOf(address.villageCode()), String.valueOf(address.line1())));
        images.forEach(image -> hashed.add(image.type() + ":" + image.sha256()));
        return new ReturneeData(record.recordId(), transactionId, nationalId, protector.nationalIdHash(nationalId),
                record.fullNameKh().strip(), record.fullNameEn().strip(), record.sex(), record.dateOfBirth(), blankToNull(record.phone()),
                record.returnDate(), record.returnFrom(), record.returnReason(), record.employmentStatus(), address.provinceCode(),
                address.districtCode(), address.communeCode(), address.villageCode(), blankToNull(address.line1()), commune, village,
                record.updatedAt(), Hashing.contentHash(hashed));
    }

    private List<String> storeDocuments(Long returneeId, List<DecodedImage> images) {
        List<String> changed = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (DecodedImage image : images) {
            PersonDocument document = documents.findByReturneeIdAndType(returneeId, image.type())
                    .orElseGet(() -> new PersonDocument(returneeId, image.type()));
            if (document.holds(image.sha256())) {
                continue;
            }
            Image previous = document.getImage();
            document.replace(imageStore.save(image.content(), image.contentType()), now);
            documents.save(document);
            if (previous != null) {
                imageStore.delete(previous);
            }
            changed.add(image.type() == DocumentType.PHOTO ? "photo" : "nationalIdCard");
        }
        return changed.stream().distinct().toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
