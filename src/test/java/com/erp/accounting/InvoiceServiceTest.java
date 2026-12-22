package com.erp.accounting.service;

import com.erp.accounting.entity.Invoice;
import com.erp.accounting.enums.InvoiceStatus;
import com.erp.accounting.repository.InvoiceRepository;
import com.erp.accounting.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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

    // Helpers (Avoid repetitive writing for item creation for example)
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


}