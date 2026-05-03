package com.smart.consumption.entity;

import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "model_training_record")
public class ModelTrainingRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    @Column(nullable = false)
    private LocalDateTime trainingTime;
    
    @Column(nullable = false)
    private Integer totalRecords;
    
    @Column(nullable = false)
    private Integer trainingRecords;
    
    @Column(nullable = false)
    private Integer testRecords;
    
    @Column(precision = 5, scale = 4)
    private Double accuracy;
    
    @Column(precision = 5, scale = 4)
    private Double precision;
    
    @Column(precision = 5, scale = 4)
    private Double recall;
    
    @Column(precision = 5, scale = 4)
    private Double f1Score;
    
    @Column(columnDefinition = "TEXT")
    private String modelDetails;
    
    @Column(columnDefinition = "TEXT")
    private String featureImportance;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (trainingTime == null) {
            trainingTime = LocalDateTime.now();
        }
    }
}
