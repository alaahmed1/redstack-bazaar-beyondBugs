package com.redstack.bazaar.dto;

import com.redstack.bazaar.enums.Category;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public class ProductRequest {

    // Text limits match the VARCHAR2(255 CHAR) columns of PRODUCT.
    @NotBlank
    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String description;

    @NotNull
    @Positive
    // Reject extra decimals instead of letting the database round them
    // silently. The 12-digit limit fits the NUMBER(19,3) column and is the
    // largest range a browser can send without losing precision.
    @Digits(integer = 12, fraction = 3,
            message = "Price must have at most 12 whole digits and 3 decimal places")
    private BigDecimal price;

    @PositiveOrZero
    private Integer stock;

    @NotNull
    private Category category;

    @Size(max = 255)
    private String size;

    private Integer warrantyMonths;

    @Size(max = 255)
    private String material;

    private Integer minAge;

    // Vendor selected by admin
    private UUID vendorId;

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        // 1.2500 is the same amount as 1.250: drop surplus zeros before the
        // decimal-place check. Digits other than zero are left for it to reject.
        if (price != null && price.scale() > 3 && price.stripTrailingZeros().scale() <= 3) {
            price = price.setScale(3);
        }
        this.price = price;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(Integer warrantyMonths) {
        this.warrantyMonths = warrantyMonths;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public Integer getMinAge() {
        return minAge;
    }

    public void setMinAge(Integer minAge) {
        this.minAge = minAge;
    }
}