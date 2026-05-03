package com.smart.consumption.entity;

import lombok.Data;
import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "weekly_report")
public class WeeklyReport {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    @Column(nullable = false)
    private LocalDate startDate;
    
    @Column(nullable = false)
    private LocalDate endDate;
    
    @Column(nullable = false)
    private Integer weekNumber;
    
    @Column(nullable = false, precision = 10, scale = 2)
    private java.math.BigDecimal totalAmount;
    
    @Column(nullable = false)
    private Integer totalRecords;
    
    @Column(nullable = false)
    private Integer impulsiveCount;
    
    @Column(precision = 5, scale = 4)
    private Double impulsiveRate;
    
    @Column(columnDefinition = "TEXT")
    private String categoryStats;
    
    @Column(columnDefinition = "TEXT")
    private String moodStats;
    
    @Column(columnDefinition = "TEXT")
    private String moodSensitiveScenarios;
    
    @Column(columnDefinition = "TEXT")
    private String suggestions;
    
    @Column(columnDefinition = "TEXT")
    private String insights;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
