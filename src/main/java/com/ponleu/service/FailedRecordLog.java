package com.ponleu.service;

import com.ponleu.config.StorageProperties;
import com.ponleu.model.FailedRecord;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class FailedRecordLog {

    private final Path directory;
    private final JsonMapper jsonMapper;
    private final ReentrantLock lock = new ReentrantLock();

    public FailedRecordLog(StorageProperties storage, JsonMapper jsonMapper) {
        this.directory = Path.of(storage.path()).resolve("failed-records");
        this.jsonMapper = jsonMapper;
    }

    public Path fileFor(LocalDate day) {
        return directory.resolve("failed-records-" + day + ".jsonl");
    }

    public void append(FailedRecord record) {
        String line = jsonMapper.writeValueAsString(record) + "\n";
        Path file = fileFor(record.failedAt().toLocalDate());
        lock.lock();
        try {
            Files.createDirectories(directory);
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            lock.unlock();
        }
    }
}
