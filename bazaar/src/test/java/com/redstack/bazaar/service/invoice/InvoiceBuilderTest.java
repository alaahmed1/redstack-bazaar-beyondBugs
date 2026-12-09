package com.redstack.bazaar.service.invoice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests for the invoice money math (F11): subtotal, fees, 5% VAT, OMR rounding. */
class InvoiceBuilderTest {

    @Test
    void emptyInvoiceIsAllZeroAtThreeDecimals() {
        InvoiceCalculation calc = new InvoiceBuilder().build();

        assertThat(calc.subtotal()).isEqualByComparingTo("0.000");
        assertThat(calc.feesTotal()).isEqualByComparingTo("0.000");
        assertThat(calc.vatTotal()).isEqualByComparingTo("0.000");
        assertThat(calc.grandTotal()).isEqualByComparingTo("0.000");
        // scale is exactly 3 (OMR)
        assertThat(calc.grandTotal().scale()).isEqualTo(3);
    }

    @Test
    void singleLineAppliesFeesThenFivePercentVat() {
        // subtotal 100, fee 2  ->  VAT = 5% of 102 = 5.100  ->  grand = 107.100
        InvoiceCalculation calc = new InvoiceBuilder()
                .addLine(new BigDecimal("100"), new BigDecimal("2"))
                .build();

        assertThat(calc.subtotal()).isEqualByComparingTo("100.000");
        assertThat(calc.feesTotal()).isEqualByComparingTo("2.000");
        assertThat(calc.vatTotal()).isEqualByComparingTo("5.100");
        assertThat(calc.grandTotal()).isEqualByComparingTo("107.100");
    }

    @Test
    void multipleLinesAreSummed() {
        InvoiceCalculation calc = new InvoiceBuilder()
                .addLine(new BigDecimal("10.000"), new BigDecimal("0.200"))
                .addLine(new BigDecimal("5.000"), new BigDecimal("5.000"))
                .build();

        // subtotal 15, fees 5.200, vat = 5% of 20.200 = 1.010, grand = 21.210
        assertThat(calc.subtotal()).isEqualByComparingTo("15.000");
        assertThat(calc.feesTotal()).isEqualByComparingTo("5.200");
        assertThat(calc.vatTotal()).isEqualByComparingTo("1.010");
        assertThat(calc.grandTotal()).isEqualByComparingTo("21.210");
    }

    @Test
    void vatIsRoundedHalfUpToThreeDecimals() {
        // subtotal 3.333, no fee -> VAT = 3.333 * 0.05 = 0.16665 -> HALF_UP -> 0.167
        InvoiceCalculation calc = new InvoiceBuilder()
                .addLine(new BigDecimal("3.333"), BigDecimal.ZERO)
                .build();

        assertThat(calc.vatTotal()).isEqualByComparingTo("0.167");
        assertThat(calc.grandTotal()).isEqualByComparingTo("3.500");
    }

    @Test
    void nullLineAmountsAreRejected() {
        assertThatThrownBy(() -> new InvoiceBuilder().addLine(null, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
