package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.ProductResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.throwable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ExchangeRateClient exchangeRateClient;

    @InjectMocks
    private ProductService productService;

    private Product product(UUID id, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName("Test product");
        product.setStock(stock);
        return product;
    }

    @Test
    void adjustStockDeductsStock() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 10);

        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Product result = productService.adjustStock(id, -3);

        assertThat(result.getStock()).isEqualTo(7);
        verify(productRepository).saveAndFlush(product);
    }

    @Test
    void adjustStockRestocksProduct() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 7);

        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Product result = productService.adjustStock(id, 3);

        assertThat(result.getStock()).isEqualTo(10);
        verify(productRepository).saveAndFlush(product);
    }

    @Test
    void adjustStockRejectsInsufficientStock() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 2);

        when(productRepository.findById(id)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.adjustStock(id, -3))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(product.getStock()).isEqualTo(2);
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustStockRejectsZeroAdjustment() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> productService.adjustStock(id, 0))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(productRepository, never()).findById(any());
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustStockRejectsStockAboveIntegerLimit() {
        UUID id = UUID.randomUUID();
        Product product = product(id, Integer.MAX_VALUE);

        when(productRepository.findById(id)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.adjustStock(id, 1))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustStockReturns404ForUnknownProduct() {
        UUID id = UUID.randomUUID();

        when(productRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.adjustStock(id, -1))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustStockReportsOptimisticLockConflict() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 5);

        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenThrow(new OptimisticLockingFailureException("Version conflict"));

        assertThatThrownBy(() -> productService.adjustStock(id, -1))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void getProductByIdConvertsPriceWhenRateIsAvailable() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 5);
        product.setPrice(new BigDecimal("10.000"));

        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(exchangeRateClient.getExchangeRate("USD"))
                .thenReturn(new BigDecimal("2.6"));

        ProductResponse response = productService.getProductById(id, "usd");

        // 10.000 OMR * 2.6, rounded to 2 dp.
        assertThat(response.getPrice()).isEqualByComparingTo("26.00");
        assertThat(response.getCurrency()).isEqualTo("USD");
    }

    @Test
    void getProductByIdFallsBackToOmrWhenRateIsUnavailable() {
        UUID id = UUID.randomUUID();
        Product product = product(id, 5);
        product.setPrice(new BigDecimal("10.000"));

        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(exchangeRateClient.getExchangeRate("USD")).thenReturn(null);

        ProductResponse response = productService.getProductById(id, "usd");

        // Rate lookup failed: price stays in OMR, unconverted.
        assertThat(response.getPrice()).isEqualByComparingTo("10.000");
        assertThat(response.getCurrency()).isEqualTo("OMR");
    }

    @Test
    void searchProductsRejectsMinPriceAboveMaxPrice() {
        assertThatThrownBy(() -> productService.searchProducts(
                null, null, new BigDecimal("10"), new BigDecimal("5"),
                PageRequest.of(0, 10)))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void searchProductsRejectsUnknownSortField() {
        assertThatThrownBy(() -> productService.searchProducts(
                null, null, null, null,
                PageRequest.of(0, 10, Sort.by("bogus"))))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
