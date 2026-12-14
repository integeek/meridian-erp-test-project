package com.erp.accounting.service;

import com.erp.accounting.entity.Invoice;
import com.erp.accounting.entity.Payment;
import com.erp.accounting.enums.InvoiceStatus;
import com.erp.accounting.repository.InvoiceRepository;
import com.erp.accounting.repository.PaymentRepository;
import com.erp.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private PaymentRepository paymentRepository;
    @InjectMocks private InvoiceService invoiceService;

    @BeforeEach
    void saveReturnsWhatItReceives() {
        lenient().when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(call -> call.getArgument(0));
    }

    // Helpers (Avoid repetitive writing for item creation for ex)
    private InvoiceForm formWithCustomer(String customer) {
        InvoiceForm form = new InvoiceForm();
        form.setCustomerName(customer);
        return form;
    }

    private InvoiceForm.Item item(String description, int qty, String unitPrice) {
        InvoiceForm.Item it = new InvoiceForm.Item();
        it.setDescription(description);
        it.setQuantity(qty);
        it.setUnitPrice(new BigDecimal(unitPrice));
        return it;
    }

    // INV-01
    @Test
    void save_newInvoice_isDraftWithNumberAndZeroTotal() {
        when(invoiceRepository.count()).thenReturn(41L);
        InvoiceForm form = formWithCustomer("test");
        form.setIssueDate(LocalDate.of(2026, 12, 10));
        form.setDueDate(LocalDate.of(2026, 12, 14));

        Invoice saved = invoiceService.save(form);

        assertThat(saved.getStatus()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(saved.getInvoiceNumber()).isEqualTo("INV-0042");
        assertThat(saved.getCustomerName()).isEqualTo("test");
        assertThat(saved.getIssueDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(saved.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(saved.getTotal()).isEqualByComparingTo("0");
    }

    //INV-02: only the required field
    @Test
    void save_onlyCustomer_isAcceptedAsDraft() {
        Invoice saved = invoiceService.save(formWithCustomer("test"));

        assertThat(saved.getStatus()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(saved.getIssueDate()).isNull();
        assertThat(saved.getDueDate()).isNull();
        assertThat(saved.getTotal()).isEqualByComparingTo("0");
    }

    //INV-03
    @Test
    void save_dueDateBeforeIssueDate_isRejected() {
        InvoiceForm form = formWithCustomer("test");
        form.setIssueDate(LocalDate.of(3554, 12, 10));
        form.setDueDate(LocalDate.of(1023, 12, 14));

        assertThatThrownBy(() -> invoiceService.save(form))
                .isInstanceOf(RuntimeException.class);
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void save_dueDateOneDayBeforeIssueDate_isRejected() {
        InvoiceForm form = formWithCustomer("test");
        form.setIssueDate(LocalDate.of(2026, 12, 14));
        form.setDueDate(LocalDate.of(2026, 12, 13));

        assertThatThrownBy(() -> invoiceService.save(form))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void save_dueDateEqualsIssueDate_isAccepted() {
        InvoiceForm form = formWithCustomer("test");
        form.setIssueDate(LocalDate.of(2026, 12, 14));
        form.setDueDate(LocalDate.of(2026, 12, 14));

        Invoice saved = invoiceService.save(form);

        assertThat(saved.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 14));
    }

    //INV-04
    @Test
    void save_computesSubtotalTaxAndTotal() {
        InvoiceForm form = formWithCustomer("test");
        form.setTaxRate(new BigDecimal("10"));
        form.setItems(List.of(item("computer", 10, "100"), item("mouse", 2, "50")));

        Invoice saved = invoiceService.save(form);

        // 10*100 (computer) + 2*50 (mouse) = 1100 (subtotal)
        // 10% tax is 110 so the total should be 1100 + 110 t= 1210
        assertThat(saved.getItems()).hasSize(2);
        assertThat(saved.getSubtotal()).isEqualByComparingTo("1100");
        assertThat(saved.getTaxAmount()).isEqualByComparingTo("110");
        assertThat(saved.getTotal()).isEqualByComparingTo("1210");
    }

//    // The same thing but try with 3 different price and tax param
//    @ParameterizedTest(name = "price {0}, tax 5% -> tax {1}, total {2}")
//    @CsvSource({
//            "10.00, 0.50, 10.50",
//            "10.05, 0.50, 10.55",
//            "10.10, 0.51, 10.61"
//    })

//    // !!! TBD (To be determined): Extra testing
//    void save_taxIsRoundedToTwoDecimals(String price, String expectedTax, String expectedTotal) {
//        InvoiceForm form = formWithCustomer("test");
//        form.setTaxRate(new BigDecimal("5"));
//        form.setItems(List.of(item("service", 1, price)));
//
//        Invoice saved = invoiceService.save(form);
//
//        assertThat(saved.getTaxAmount()).isEqualByComparingTo(expectedTax);
//        assertThat(saved.getTotal()).isEqualByComparingTo(expectedTotal);
//    }
//
//    // Goal is to ensure an invoice total should never become negative.
//    @ParameterizedTest(name = "subtotal 100, discount {0} -> total {1}")
//    @CsvSource({
//            "20,  80",
//            "100, 0",
//            "150, 0"
//    })
//    void save_discountIsAppliedAndTotalNeverNegative(String discount, String expectedTotal) {
//        InvoiceForm form = formWithCustomer("test");
//        form.setDiscount(new BigDecimal(discount));
//        form.setItems(List.of(item("service", 1, "100")));
//
//        Invoice saved = invoiceService.save(form);
//
//        assertThat(saved.getTotal()).isEqualByComparingTo(expectedTotal);
//    }
//
//    @Test
//    void save_ignoresLinesWithBlankDescription() {
//        InvoiceForm form = formWithCustomer("test");
//        form.setItems(List.of(item("   ", 5, "999"), item("mouse", 2, "50")));
//
//        Invoice saved = invoiceService.save(form);
//
//        assertThat(saved.getItems()).hasSize(1);
//        assertThat(saved.getSubtotal()).isEqualByComparingTo("100");
//    }
//
//    @Test
//    void save_negativeQuantityCountsAsZero() {
//        // Spec (assumed): quantity below 1 gives a line total of 0
//        InvoiceForm form = formWithCustomer("test");
//        form.setItems(List.of(item("mouse", -3, "50")));
//
//        Invoice saved = invoiceService.save(form);
//
//        assertThat(saved.getSubtotal()).isEqualByComparingTo("0");
//    }

//    // !!!TBD payment status
//    // Not included in the excel (test cases), to be determined to keep or not
//    @ParameterizedTest(name = "total 100, paid {0} -> {1}")
//    @CsvSource({
//            "0,      DRAFT",     // nothing paid: status unchanged
//            "50,     PARTIAL",
//            "99.99,  PARTIAL",   // boundary just below total
//            "100,    PAID",      // boundary: paid = total
//            "150,    PAID"       // overpaid
//    })
//    void refreshStatus_followsAmountPaid(String paid, InvoiceStatus expected) {
//        Invoice invoice = new Invoice();
//        invoice.setId(UUID.randomUUID());
//        invoice.setStatus(InvoiceStatus.DRAFT);
//        invoice.setTotal(new BigDecimal("100"));
//        when(paymentRepository.sumByInvoiceId(invoice.getId())).thenReturn(new BigDecimal(paid));
//
//        invoiceService.refreshStatus(invoice);
//
//        assertThat(invoice.getStatus()).isEqualTo(expected);
//    }
//
//    @Test
//    void amountPaid_isZeroWhenNoPayment() {
//        UUID id = UUID.randomUUID();
//        when(paymentRepository.sumByInvoiceId(id)).thenReturn(null);
//
//        assertThat(invoiceService.amountPaid(id)).isEqualByComparingTo("0");
//    }
//
//    @Test
//    void recordPayment_savesPaymentLinkedToInvoice() {
//        UUID id = UUID.randomUUID();
//        Invoice invoice = new Invoice();
//        invoice.setId(id);
//        invoice.setTotal(new BigDecimal("100"));
//        when(invoiceRepository.findById(id)).thenReturn(Optional.of(invoice));
//        when(paymentRepository.sumByInvoiceId(id)).thenReturn(new BigDecimal("100"));
//        Payment payment = new Payment();
//
//        invoiceService.recordPayment(id, payment);
//
//        verify(paymentRepository).save(payment);
//        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
//    }
//
//    // Get/delete
//    // Not included in the excel (test cases), to be determined to keep or not
//    @Test
//    void get_unknownId_throwsResourceNotFound() {
//        UUID id = UUID.randomUUID();
//        when(invoiceRepository.findById(id)).thenReturn(Optional.empty());
//
//        assertThatThrownBy(() -> invoiceService.get(id))
//                .isInstanceOf(ResourceNotFoundException.class);
//    }
//
//    @Test
//    void delete_callsRepository() {
//        UUID id = UUID.randomUUID();
//
//        invoiceService.delete(id);
//
//        verify(invoiceRepository).deleteById(id);
//    }
}