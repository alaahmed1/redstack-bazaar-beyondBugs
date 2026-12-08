package com.redstack.bazaar;

import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.service.category.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CategoryRuleTest {

    private Product product;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setPrice(new BigDecimal("100"));
    }

    // Test valid clothing size
    @Test
    void validClothesSize() {
        product.setSize("M");

        assertDoesNotThrow(() -> new ClothesRule().validate(product));
    }

    // Test invalid clothing size
    @Test
    void invalidClothesSize() {
        product.setSize("XXXL");

        assertThrows(IllegalArgumentException.class,
                () -> new ClothesRule().validate(product));
    }

    // Test valid warranty
    @Test
    void validWarranty() {
        product.setWarrantyMonths(12);

        assertDoesNotThrow(() -> new ElectronicsRule().validate(product));
    }

    // Test invalid warranty
    @Test
    void invalidWarranty() {
        product.setWarrantyMonths(0);

        assertThrows(IllegalArgumentException.class,
                () -> new ElectronicsRule().validate(product));
    }

    // Test valid material
    @Test
    void validMaterial() {
        product.setMaterial("Wood");

        assertDoesNotThrow(() -> new FurnitureRule().validate(product));
    }

    // Test empty material
    @Test
    void invalidMaterial() {
        product.setMaterial("");

        assertThrows(IllegalArgumentException.class,
                () -> new FurnitureRule().validate(product));
    }

    // Test valid toy age
    @Test
    void validToyAge() {
        product.setMinAge(5);

        assertDoesNotThrow(() -> new ToysRule().validate(product));
    }

    // Test invalid toy age
    @Test
    void invalidToyAge() {
        product.setMinAge(19);

        assertThrows(IllegalArgumentException.class,
                () -> new ToysRule().validate(product));
    }

    // Test invalid price
    @Test
    void invalidPrice() {
        product.setPrice(BigDecimal.ZERO);
        product.setSize("M");

        assertThrows(IllegalArgumentException.class,
                () -> new ClothesRule().validate(product));
    }

    // Test electronics fee
    @Test
    void electronicsFee() {
        assertEquals(new BigDecimal("2.00"),
                new ElectronicsRule().extraFee(product.getPrice()));
    }

    // Test furniture fee
    @Test
    void furnitureFee() {
        assertEquals(new BigDecimal("5"),
                new FurnitureRule().extraFee(product.getPrice()));
    }

    // Test clothes fee
    @Test
    void clothesFee() {
        assertEquals(BigDecimal.ZERO,
                new ClothesRule().extraFee(product.getPrice()));
    }

    // Test toys fee
    @Test
    void toysFee() {
        assertEquals(BigDecimal.ZERO,
                new ToysRule().extraFee(product.getPrice()));
    }
}