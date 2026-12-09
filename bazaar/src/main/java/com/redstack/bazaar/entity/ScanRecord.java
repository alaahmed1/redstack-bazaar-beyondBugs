
package com.redstack.bazaar.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;


@Entity
@Table(name = "SCAN_RECORD")
public class ScanRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private LocalDateTime timestamp;

    private String sourceIp;

    @Column(length = 2000)
    private String input;

    @ElementCollection
    @OrderColumn(name = "box_index")
    @CollectionTable(
            name = "SCAN_RECORD_OUTPUT",
            joinColumns = @JoinColumn(name = "scan_record_id")
    )
    @Column(name = "box_total")
    private List<Integer> output;
    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;
    private String username;

    public ScanRecord() {}

    public UUID getId() {
        return id;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getSourceIp() {
        return sourceIp;
    }

    public void setSourceIp(String sourceIp) {
        this.sourceIp = sourceIp;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public List<Integer> getOutput() {
        return output;
    }

    public void setOutput(List<Integer> output) {
        this.output = output;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}
