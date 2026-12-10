package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.ProductRequest;
import com.redstack.bazaar.dto.ProductResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import com.redstack.bazaar.service.category.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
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

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private VendorProfileRepository vendorProfileRepository;

    // Rules for each category
    private final Map<Category, CategoryRule> categoryRules = Map.of(
            Category.CLOTHES, new ClothesRule(),
            Category.ELECTRONICS, new ElectronicsRule(),
            Category.FURNITURE, new FurnitureRule(),
            Category.TOYS, new ToysRule()
    );

    // Fields a client may sort the product list by
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "id", "name", "description", "price", "stock", "category",
            "size", "warrantyMonths", "material", "minAge");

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

        pageable.getSort().forEach(order -> {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown sort field");
            }
        });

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

    // The signed-in vendor's own products. The vendor comes from the login,
    // never from the request, so one vendor cannot ask for another's list.
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('VENDOR')")
    public java.util.List<ProductResponse> getOwnProducts() {

        VendorProfile vendor = vendorProfileRepository
                .findByUser_Id(getCurrentUser().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Vendor profile not found"));

        return productRepository.findByVendor_IdOrderByNameAsc(vendor.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Add a new product
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDOR')")
    public ProductResponse addProduct(ProductRequest request) {

        AppUser user = getCurrentUser();
        VendorProfile vendor;

        if (user.getRole() == Role.ADMIN) {

            if (request.getVendorId() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Vendor ID is required");
            }

            vendor = vendorProfileRepository.findById(request.getVendorId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Vendor not found"));

        } else {
            vendor = getApprovedVendor(user);
        }

        Product product = new Product();
        product.setVendor(vendor);

        // Set initial stock only when creating a product
        if (request.getStock() == null || request.getStock() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Valid stock is required");
        }

        product.setStock(request.getStock());

        updateFields(product, request);
        validateProduct(product);

        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    // Update an existing product
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDOR')")
    public ProductResponse updateProduct(UUID id, ProductRequest request) {

        Product product = findProduct(id);

        checkOwnership(product);

        updateFields(product, request);
        validateProduct(product);

        Product updatedProduct = productRepository.save(product);

        return toResponse(updatedProduct);
    }

    // Delete product by ID
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDOR')")
    public void deleteProduct(UUID id) {

        Product product = findProduct(id);

        checkOwnership(product);

        productRepository.delete(product);
    }

    // Get the logged-in user
    private AppUser getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required");
        }

        return appUserRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }

    // Check vendor approval
    private VendorProfile getApprovedVendor(AppUser user) {

        if (user.getRole() != Role.VENDOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Vendor access required");
        }

        VendorProfile vendor = vendorProfileRepository
                .findByUser_Id(user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Vendor profile not found"));

        if (vendor.getStatus() != VendorStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Vendor is not approved");
        }

        return vendor;
    }

    // Check product ownership
    private void checkOwnership(Product product) {

        AppUser user = getCurrentUser();

        if (user.getRole() == Role.ADMIN) {
            return;
        }

        VendorProfile vendor = getApprovedVendor(user);

        if (product.getVendor() == null ||
                !vendor.getId().equals(product.getVendor().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own this product");
        }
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

    @Transactional
    public Product adjustStock(UUID productId, int adjustment) {

        if (adjustment == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Stock adjustment cannot be zero");
        }

        Product product = findProduct(productId);

        long updatedStock = (long) product.getStock() + adjustment;

        if (updatedStock < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Insufficient stock for product " + product.getName());
        }

        if (updatedStock > Integer.MAX_VALUE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Stock limit exceeded");
        }

        product.setStock((int) updatedStock);

        try {
            return productRepository.saveAndFlush(product);
        } catch (OptimisticLockingFailureException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock changed concurrently for product " + product.getName()
                            + ", please retry");
        }
    }

    // Find product or return 404
    private Product findProduct(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));
    }

    // Update listing details without changing stock
    private void updateFields(Product product, ProductRequest request) {
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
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