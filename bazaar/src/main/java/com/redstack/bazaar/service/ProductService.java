package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.ProductRequest;
import com.redstack.bazaar.dto.ProductResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.service.category.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ExchangeRateClient exchangeRateClient;

    // Rules for each category
    private final Map<Category, CategoryRule> categoryRules = Map.of(
            Category.CLOTHES, new ClothesRule(),
            Category.ELECTRONICS, new ElectronicsRule(),
            Category.FURNITURE, new FurnitureRule(),
            Category.TOYS, new ToysRule()
    );

    // Get all products
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Search and filter products
    public Page<ProductResponse> searchProducts(
            Category category,
            String q,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable) {

        if (minPrice != null && maxPrice != null &&
                minPrice.compareTo(maxPrice) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Minimum price cannot exceed maximum price");
        }

        return productRepository.searchProducts(
                category, q, minPrice, maxPrice, pageable
        ).map(this::toResponse);
    }

    // Get product with requested currency
    public ProductResponse getProductById(UUID id, String currency) {

        Product product = findProduct(id);
        ProductResponse response = toResponse(product);

        currency = currency.toUpperCase(Locale.ROOT);

        BigDecimal rate = exchangeRateClient.getExchangeRate(currency);

        // Convert price if rate is available
        if (rate != null && rate.signum() > 0 &&
                !currency.equals("OMR")) {

            BigDecimal convertedPrice = product.getPrice()
                    .multiply(rate)
                    .setScale(2, RoundingMode.HALF_UP);

            response.setPrice(convertedPrice);
            response.setCurrency(currency);
        }

        return response;
    }

    // Add a new product
    public ProductResponse addProduct(ProductRequest request) {
        Product product = new Product();

        updateFields(product, request);
        validateProduct(product);

        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    // Update an existing product
    public ProductResponse updateProduct(UUID id, ProductRequest request) {
        Product product = findProduct(id);

        updateFields(product, request);
        validateProduct(product);

        Product updatedProduct = productRepository.save(product);

        return toResponse(updatedProduct);
    }

    // Delete product by ID
    public void deleteProduct(UUID id) {
        Product product = findProduct(id);
        productRepository.delete(product);
    }

    // Validate product category rules
    private void validateProduct(Product product) {

        if (product.getCategory() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Category is required");
        }

        try {
            categoryRules.get(product.getCategory()).validate(product);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    // Calculate extra fee for an order line
    public BigDecimal calculateExtraFee(Category category, BigDecimal price) {
        return categoryRules.get(category).extraFee(price);
    }

    // Find product or return 404
    private Product findProduct(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));
    }

    // Copy request data to product
    private void updateFields(Product product, ProductRequest request) {
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());
        product.setCategory(request.getCategory());
        product.setSize(request.getSize());
        product.setWarrantyMonths(request.getWarrantyMonths());
        product.setMaterial(request.getMaterial());
        product.setMinAge(request.getMinAge());
    }

    // Convert product to response DTO
    private ProductResponse toResponse(Product product) {
        ProductResponse response = new ProductResponse();

        response.setId(product.getId());
        response.setName(product.getName());
        response.setDescription(product.getDescription());
        response.setPrice(product.getPrice());
        response.setStock(product.getStock());
        response.setCategory(product.getCategory());
        response.setSize(product.getSize());
        response.setWarrantyMonths(product.getWarrantyMonths());
        response.setMaterial(product.getMaterial());
        response.setMinAge(product.getMinAge());

        return response;
    }
}