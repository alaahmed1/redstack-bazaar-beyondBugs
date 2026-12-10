package com.redstack.bazaar.dto;

import com.redstack.bazaar.enums.Category;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static boolean priceIsValid(BigDecimal price) {
        ProductRequest request = new ProductRequest();
        request.setName("Test product");
        request.setCategory(Category.TOYS);
        request.setPrice(price);
        return validator.validate(request).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.001", "1", "1.2", "1.25", "1.255", "1E+3",
            "1.2500", "1.25500000", "100.0000", "999999999999.999", "999999999999.9990"})
    void acceptsPricesWithUpToThreeMeaningfulDecimals(String price) {
        assertThat(priceIsValid(new BigDecimal(price))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.2555", "0.0001", "1.25550", "1.2500000000000000001"})
    void rejectsMoreThanThreeDecimals(String price) {
        assertThat(priceIsValid(new BigDecimal(price))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1000000000000", "1E+16", "0", "0.000", "0.0000", "-1", "-0.001"})
    void rejectsTooLargeZeroAndNegativePrices(String price) {
        assertThat(priceIsValid(new BigDecimal(price))).isFalse();
    }

    @Test
    void normalisesSurplusZerosWithoutChangingTheAmount() {
        ProductRequest request = new ProductRequest();
        request.setPrice(new BigDecimal("1.2500"));
        assertThat(request.getPrice()).isEqualTo(new BigDecimal("1.250"));
    }

    @Test
    void rejectsMissingPrice() {
        assertThat(priceIsValid(null)).isFalse();
    }
}
