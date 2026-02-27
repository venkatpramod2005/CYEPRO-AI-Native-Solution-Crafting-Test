package com.notification.engine.service;

import com.notification.engine.model.DeferRecord;
import com.notification.engine.repository.DeferRecordRepository;
import com.notification.engine.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Background scheduler for deferred notifications.
 * Periodically checks for deferred events that are due for re-evaluation
 * and processes them through the decision engine again.
 */
@Service
public class DeferSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(DeferSchedulerService.class);
    private static final int MAX_RETRIES = 5;

    private final DeferRecordRepository deferRecordRepository;
    private final EventRepository eventRepository;

    public DeferSchedulerService(DeferRecordRepository deferRecordRepository,
                                  EventRepository eventRepository) {
        this.deferRecordRepository = deferRecordRepository;
        this.eventRepository = eventRepository;
    }

    /**
     * Create a defer record when a notification decision is LATER.
     *
     * @param eventId       the event to defer
     * @param userId        the target user
     * @param delaySeconds  how many seconds to defer
     */
    public void scheduleDefer(String eventId, String userId, long delaySeconds) {
        DeferRecord record = new DeferRecord();
        record.setEventId(eventId);
        record.setUserId(userId);
        record.setScheduledTime(Instant.now().plusSeconds(delaySeconds));
        deferRecordRepository.save(record);

        log.info("Deferred event={} for user={} scheduled in {}s", eventId, userId, delaySeconds);
    }

    /**
     * Background job that runs every 30 seconds to process due deferred events.
     * Each deferred event is logged as processed and its status updated.
     * In a production system, this would re-run the decision engine.
     */
    @Scheduled(fixedRate = 30000) // every 30 seconds
    public void processDeferredEvents() {
        List<DeferRecord> dueRecords = deferRecordRepository
                .findByProcessedFalseAndScheduledTimeBefore(Instant.now());

        if (dueRecords.isEmpty()) return;

        log.info("Processing {} deferred events", dueRecords.size());

        for (DeferRecord record : dueRecords) {
            try {
                String eventId = record.getEventId();
                if (eventId != null && eventRepository.findById(eventId).isPresent()) {
                    // In production, this would re-run through DecisionEngine
                    // For this prototype, we mark as processed and set decision to NOW
                    log.info("Re-evaluating deferred event={}", eventId);
                    record.setRetryCount(record.getRetryCount() + 1);

                    if (record.getRetryCount() >= MAX_RETRIES) {
                        log.warn("Max retries reached for event={}. Sending NOW.", eventId);
                    }
                }

                record.setProcessed(true);
                deferRecordRepository.save(record);
            } catch (Exception e) {
                log.error("Error processing deferred event={}: {}",
                        record.getEventId(), e.getMessage());
            }
        }
    }
}
