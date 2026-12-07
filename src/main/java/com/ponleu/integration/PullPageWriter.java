package com.ponleu.integration;

import com.ponleu.ingestion.EventIngestionService;
import com.ponleu.ingestion.IngestionChannel;
import com.ponleu.ingestion.IngestionResult;
import com.ponleu.source.SourceSystem;
import com.ponleu.source.SyncCheckpointService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PullPageWriter {

    private final EventIngestionService ingestion;
    private final SyncCheckpointService checkpoints;

    public PullPageWriter(EventIngestionService ingestion, SyncCheckpointService checkpoints) {
        this.ingestion = ingestion;
        this.checkpoints = checkpoints;
    }

    @Transactional
    public IngestionResult write(SourceSystem source, Long checkpointId, Received<ReturneePage> page, String nextCursor) {
        IngestionResult result = ingestion.ingest(source, IngestionChannel.SCHEDULED_PULL, page.transactionId(),
                ReturneeFeed.SERVICE, page.body().data());
        checkpoints.advanceCursor(checkpointId, nextCursor);
        return result;
    }
}
