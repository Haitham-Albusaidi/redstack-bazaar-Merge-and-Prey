package com.redstack_bazaar.Merge_and_Prey.Entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "scan_records")
public class ScanRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime timestamp;

    @NotBlank
    @Size(max = 45)
    @Column(nullable = false, length = 45)
    private String sourceIp;

    @NotBlank
    @Column(nullable = false)
    @Pattern(regexp = "[a-z_]+")
    @Lob
    private String input;

    @NotBlank
    @Lob
    @Column(nullable = false)
    private String output;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scanned_by_id")
    private AppUser scannedBy;


    public UUID getId() {
        return id;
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

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    @PrePersist
    protected void onCreate() {
        this.timestamp = LocalDateTime.now();
    }
    public LocalDateTime gettimestamp() {
        return timestamp;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public AppUser getScannedBy() {
        return scannedBy;
    }

    public void setScannedBy(AppUser scannedBy) {
        this.scannedBy = scannedBy;
    }
}
