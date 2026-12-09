package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.InvoiceResponse;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.service.invoice.InvoiceBuilder;
import com.redstack.bazaar.service.invoice.InvoiceCalculation;
import com.redstack.bazaar.service.invoice.InvoiceFileWriter;
import com.redstack.bazaar.service.invoice.InvoiceNumberGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Generates and retrieves invoices (F11).
 *
 * <p>Generation runs inside the caller's checkout transaction: the invoice row
 * and the stock changes commit together, so a failure here rolls the whole
 * order back (F9).</p>
 */
@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceNumberGenerator numberGenerator;
    private final InvoiceFileWriter fileWriter;

    public InvoiceService(InvoiceRepository invoiceRepository,
                          InvoiceNumberGenerator numberGenerator,
                          InvoiceFileWriter fileWriter) {
        this.invoiceRepository = invoiceRepository;
        this.numberGenerator = numberGenerator;
        this.fileWriter = fileWriter;
    }

    /**
     * Build, persist and render the invoice for a freshly checked-out order.
     * The per-line fees were already computed and stored on each
     * {@link OrderItem} at checkout, so here we only sum and apply VAT.
     */
    @Transactional
    public Invoice generateFor(CustomerOrder order) {
        InvoiceBuilder builder = new InvoiceBuilder();
        for (OrderItem line : order.getItems()) {
            builder.addLine(line.getLineSubtotal(), line.getLineFee());
        }
        InvoiceCalculation totals = builder.build();

        Invoice invoice = new Invoice(
                order,
                numberGenerator.next(),
                order.getCustomerEmail(),
                totals.subtotal(),
                totals.feesTotal(),
                totals.vatTotal(),
                totals.grandTotal()
        );
        invoice = invoiceRepository.save(invoice);

        // Render the file last; if it fails the whole transaction rolls back.
        String path = fileWriter.write(invoice, order.getItems());
        invoice.setFilePath(path);
        return invoiceRepository.save(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getByNumber(String invoiceNumber, String requesterEmail, boolean isAdmin) {
        Invoice invoice = invoiceRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Invoice not found"));
        enforceAccess(invoice, requesterEmail, isAdmin);
        return OrderMapper.toInvoiceResponse(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getByOrderId(UUID orderId, String requesterEmail, boolean isAdmin) {
        Invoice invoice = invoiceRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Invoice not found"));
        enforceAccess(invoice, requesterEmail, isAdmin);
        return OrderMapper.toInvoiceResponse(invoice);
    }

    /** A customer may only see their own invoices; admins see all. */
    private void enforceAccess(Invoice invoice, String requesterEmail, boolean isAdmin) {
        if (!isAdmin && !invoice.getCustomerEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your invoice");
        }
    }
}
