package com.ponleu.service;

import com.ponleu.config.StorageProperties;
import com.ponleu.entity.Image;
import com.ponleu.repository.ImageRepository;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.util.Hashing;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ImageStore {

    private static final String FILE_SUFFIX = ".bin";

    private final ImageRepository images;
    private final PersonalDataProtector protector;
    private final Path directory;

    public ImageStore(ImageRepository images, PersonalDataProtector protector, StorageProperties storage) {
        this.images = images;
        this.protector = protector;
        this.directory = Path.of(storage.path()).resolve("images");
    }

    public Image save(byte[] content, String contentType) {
        String fileName = UUID.randomUUID() + FILE_SUFFIX;
        Path file = directory.resolve(fileName);
        write(file, protector.encrypt(content));
        deleteUnlessCommitted(file);
        return images.save(new Image(fileName, contentType, content.length, Hashing.sha256Hex(content)));
    }

    public byte[] read(Image image) {
        byte[] content = protector.decrypt(readFile(file(image)));
        if (!Hashing.sha256Hex(content).equals(image.getSha256())) {
            throw new IllegalStateException("Image file " + image.getFileName() + " does not match its record");
        }
        return content;
    }

    public void delete(Image image) {
        Path file = file(image);
        images.delete(image);
        deleteOnCommit(file);
    }

    private Path file(Image image) {
        return directory.resolve(image.getFileName());
    }

    private void write(Path file, byte[] encrypted) {
        try {
            Files.createDirectories(directory);
            Path partial = Files.createTempFile(directory, "upload-", ".part");
            try {
                try (FileChannel channel = FileChannel.open(partial, StandardOpenOption.WRITE)) {
                    ByteBuffer buffer = ByteBuffer.wrap(encrypted);
                    while (buffer.hasRemaining()) {
                        channel.write(buffer);
                    }
                    channel.force(true);
                }
                Files.move(partial, file, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(partial);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static byte[] readFile(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void deleteUnlessCommitted(Path file) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteFile(file);
                }
            }
        });
    }

    private static void deleteOnCommit(Path file) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteFile(file);
            }
        });
    }
}
