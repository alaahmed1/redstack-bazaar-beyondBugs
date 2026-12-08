package com.redstack.bazaar.service.invoice;

import com.redstack.bazaar.repository.InvoiceRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Year;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe generator of unique, human-readable invoice numbers of the
 * form {@code INV-<year>-<000001>}.
 *
 * <p>An {@link AtomicLong} guarantees that two concurrent checkouts never get
 * the same sequence in one JVM; the UNIQUE constraint on
 * {@code invoice_number} is the final backstop. On startup the counter is
 * seeded from the number of invoices already stored so restarts keep moving
 * forward.</p>
 */
@Component
public class InvoiceNumberGenerator {

    private final AtomicLong counter;
    private final InvoiceRepository invoiceRepository;

    @Autowired
    public InvoiceNumberGenerator(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
        this.counter = new AtomicLong(0);
    }

    /** Test constructor: start the sequence from a known value, no database. */
    public InvoiceNumberGenerator(long startFrom) {
        this.invoiceRepository = null;
        this.counter = new AtomicLong(startFrom);
    }

    @PostConstruct
    void seedFromDatabase() {
        if (invoiceRepository != null) {
            counter.set(invoiceRepository.count());
        }
    }

    /** Produce the next unique invoice number. */
    public String next() {
        long sequence = counter.incrementAndGet();
        return String.format("INV-%d-%06d", Year.now().getValue(), sequence);
    }
}
