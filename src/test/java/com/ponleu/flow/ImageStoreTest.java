package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ponleu.entity.Image;
import com.ponleu.repository.ImageRepository;
import com.ponleu.service.ImageStore;
import com.ponleu.support.IntegrationTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ImageStoreTest extends IntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13};
    private static final byte[] OTHER_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 14};

    @Autowired
    private ImageStore imageStore;

    @Autowired
    private ImageRepository images;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        clearCaseData();
        transaction = new TransactionTemplate(transactionManager);
    }

    @Test
    void removesTheFileWhenTheTransactionRollsBack() {
        String fileName = transaction.execute(status -> {
            Image image = imageStore.save(PNG, "image/png");
            assertThat(imageFile(image.getFileName())).isRegularFile();
            status.setRollbackOnly();
            return image.getFileName();
        });

        assertThat(imageFile(fileName)).doesNotExist();
        assertThat(jdbc.sql("SELECT count(*) FROM images WHERE file_name = ?").param(fileName).query(Long.class).single()).isZero();
    }

    @Test
    void readsBackWhatWasSavedAndDeletesTheFileOnlyAfterCommit() {
        Long imageId = transaction.execute(status -> imageStore.save(PNG, "image/png").getId());
        Path file = imageFile(images.findById(imageId).orElseThrow().getFileName());

        byte[] content = transaction.execute(status -> imageStore.read(images.findById(imageId).orElseThrow()));
        assertThat(content).isEqualTo(PNG);
        transaction.executeWithoutResult(status -> {
            imageStore.delete(images.findById(imageId).orElseThrow());
            images.flush();
            assertThat(file).isRegularFile();
        });
        assertThat(file).doesNotExist();
        assertThat(images.findById(imageId)).isEmpty();
    }

    @Test
    void refusesAFileThatDoesNotMatchItsRecord() throws IOException {
        Long imageId = transaction.execute(status -> imageStore.save(PNG, "image/png").getId());
        Long otherId = transaction.execute(status -> imageStore.save(OTHER_PNG, "image/png").getId());
        Files.copy(imageFile(images.findById(otherId).orElseThrow().getFileName()), imageFile(images.findById(imageId).orElseThrow().getFileName()),
                StandardCopyOption.REPLACE_EXISTING);

        assertThatThrownBy(() -> transaction.execute(status -> imageStore.read(images.findById(imageId).orElseThrow())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("does not match its record");
    }
}
