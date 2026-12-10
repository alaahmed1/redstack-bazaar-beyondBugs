package com.redstack.bazaar.service.invoice;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.SQLException;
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

    /** Used instead of the Oracle sequence when the database is H2. */
    private final AtomicLong h2Counter = new AtomicLong();
    private volatile boolean useH2Sequence;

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
     * Create the sequence only if it does not exist yet, seeded just above the
     * highest invoice number already stored. An existing sequence is never
     * dropped or reset, so restarts and extra instances keep numbers unique.
     * Database errors are not swallowed: startup fails instead of restarting
     * the numbering at 1. Runs after the schema is ready. H2 (manual testing)
     * gets an in-memory counter, seeded the same way.
     */
    @EventListener(ApplicationReadyEvent.class)
    void initSequence() {
        if (jdbcTemplate == null) {
            return;
        }

        String databaseProduct = jdbcTemplate.execute(
                (org.springframework.jdbc.core.ConnectionCallback<String>) connection ->
                        connection.getMetaData().getDatabaseProductName());

        if ("H2".equalsIgnoreCase(databaseProduct)) {
            useH2Sequence = true;
            h2Counter.set(highestStoredInvoiceNumberFromRows());
            return;
        }

        if (sequenceExists()) {
            return;
        }

        long startFrom = highestStoredInvoiceNumber() + 1;
        try {
            jdbcTemplate.execute("CREATE SEQUENCE " + SEQUENCE_NAME
                    + " START WITH " + startFrom + " INCREMENT BY 1 NOCACHE");
        } catch (DataAccessException e) {
            // Another instance may have created it between the check and here.
            if (!isNameAlreadyUsed(e)) {
                throw e;
            }
        }
    }

    private boolean sequenceExists() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_sequences WHERE sequence_name = ?",
                Integer.class, SEQUENCE_NAME);
        return count != null && count > 0;
    }

    /** Oracle ORA-00955: name is already used by an existing object. */
    private static boolean isNameAlreadyUsed(DataAccessException e) {
        return e.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == 955;
    }

    /** Highest numeric suffix among stored invoice numbers, or 0 if none. */
    private long highestStoredInvoiceNumber() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT NVL(MAX(TO_NUMBER(REGEXP_SUBSTR(invoice_number, '[0-9]+$'))), 0) FROM invoice",
                Long.class);
        return max != null ? max : 0L;
    }

    /** Same as {@link #highestStoredInvoiceNumber()}, without Oracle-only functions. */
    private long highestStoredInvoiceNumberFromRows() {
        return jdbcTemplate.query("SELECT invoice_number FROM invoice", rs -> {
            long highest = 0;

            while (rs.next()) {
                String number = rs.getString(1);

                if (number == null) {
                    continue;
                }

                int separator = number.lastIndexOf('-');
                if (separator < 0) {
                    continue;
                }

                String suffix = number.substring(separator + 1);

                if (suffix.matches("\\d+")) {
                    highest = Math.max(highest, Long.parseLong(suffix));
                }
            }

            return highest;
        });
    }

    /** Produce the next unique invoice number. */
    public String next() {
        long sequence;

        if (testCounter != null) {
            sequence = testCounter.incrementAndGet();
        } else if (useH2Sequence) {
            sequence = h2Counter.incrementAndGet();
        } else {
            sequence = nextFromOracleSequence();
        }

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
