package com.smart.consumption.entity;

import lombok.Data;
import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "consumption_record")
public class ConsumptionRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;
    
    @Column(nullable = false, length = 50)
    private String category;
    
    @Column(nullable = false)
    private Boolean isPlanned;
    
    @Column(nullable = false, length = 20)
    private String mood;
    
    @Column(length = 500)
    private String description;
    
    @Column(nullable = false)
    private LocalDateTime consumptionTime;
    
    @Column(nullable = false)
    private Boolean isImpulsive;
    
    @Column(length = 20)
    private String predictionResult;
    
    @Column(precision = 5, scale = 4)
    private BigDecimal predictionConfidence;
    
    @Column(columnDefinition = "TEXT")
    private String predictionReason;
    
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (consumptionTime == null) {
            consumptionTime = LocalDateTime.now();
        }
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
