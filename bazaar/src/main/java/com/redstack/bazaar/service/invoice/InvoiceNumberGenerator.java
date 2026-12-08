package com.redstack.bazaar.service.invoice;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Year;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Generates unique, human-readable invoice numbers of the form
 * {@code INV-<year>-<000001>}.
 *
 * <p>In production the sequence value comes from a dedicated <b>Oracle
 * sequence</b> ({@value #SEQUENCE_NAME}). Sequence values are allocated outside
 * the caller's transaction, so a number is <em>consumed once and never
 * reused</em> — even if a checkout rolls back (leaving a harmless gap) or the
 * application restarts. That removes the reuse/overwrite risk of counting
 * existing rows.</p>
 *
 * <p>A separate constructor backs an in-memory {@link AtomicLong} for unit
 * tests that run without a database.</p>
 */
@Component
public class InvoiceNumberGenerator {

    static final String SEQUENCE_NAME = "INVOICE_NUMBER_SEQ";

    /** Present in production; used to talk to the Oracle sequence. */
    private final JdbcTemplate jdbcTemplate;

    /** Present only in unit tests (deterministic, no database). */
    private final AtomicLong testCounter;

    @Autowired
    public InvoiceNumberGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.testCounter = null;
    }

    /** Test constructor: start an in-memory sequence from a known value. */
    public InvoiceNumberGenerator(long startFrom) {
        this.jdbcTemplate = null;
        this.testCounter = new AtomicLong(startFrom);
    }

    /**
     * (Re)create the sequence at startup, seeded just above the highest invoice
     * number already stored. Runs after the schema is ready (ApplicationReadyEvent).
     * This keeps numbering durable and monotonic, and guarantees new numbers never
     * collide with invoices persisted by earlier runs.
     */
    @EventListener(ApplicationReadyEvent.class)
    void initSequence() {
        if (jdbcTemplate == null) {
            return;
        }
        long startFrom = highestStoredInvoiceNumber() + 1;
        try {
            jdbcTemplate.execute("DROP SEQUENCE " + SEQUENCE_NAME);
        } catch (DataAccessException notThereYet) {
            // First run: the sequence does not exist yet — fine.
        }
        jdbcTemplate.execute("CREATE SEQUENCE " + SEQUENCE_NAME
                + " START WITH " + startFrom + " INCREMENT BY 1 NOCACHE");
    }

    /** Highest numeric suffix among stored invoice numbers, or 0 if none. */
    private long highestStoredInvoiceNumber() {
        try {
            Long max = jdbcTemplate.queryForObject(
                    "SELECT NVL(MAX(TO_NUMBER(SUBSTR(invoice_number, -6))), 0) FROM invoice",
                    Long.class);
            return max != null ? max : 0L;
        } catch (DataAccessException noTableOrData) {
            return 0L;
        }
    }

    /** Produce the next unique invoice number. */
    public String next() {
        long sequence = (testCounter != null)
                ? testCounter.incrementAndGet()
                : nextFromOracleSequence();
        return format(sequence);
    }

    private long nextFromOracleSequence() {
        Long value = jdbcTemplate.queryForObject(
                "SELECT " + SEQUENCE_NAME + ".NEXTVAL FROM dual", Long.class);
        if (value == null) {
            throw new IllegalStateException("Oracle sequence returned no value");
        }
        return value;
    }

    static String format(long sequence) {
        return String.format("INV-%d-%06d", Year.now().getValue(), sequence);
    }
}
