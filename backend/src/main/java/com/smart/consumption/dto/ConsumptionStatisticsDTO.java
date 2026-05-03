package com.smart.consumption.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ConsumptionStatisticsDTO {
    
    private Integer totalRecords;
    private BigDecimal totalAmount;
    private Integer impulsiveCount;
    private Double impulsiveRate;
    
    private List<CategoryStat> categoryStats;
    private List<MoodStat> moodStats;
    private List<MoodCategoryStat> moodCategoryStats;
    
    private Map<String, Double> personalizedMoodImpulsivityMap;
    private Map<String, Double> personalizedCategoryImpulsivityMap;
    
    private AmountBins amountBins;
    
    @Data
    public static class CategoryStat {
        private String category;
        private Integer count;
        private BigDecimal amount;
        private Double impulsiveRate;
    }
    
    @Data
    public static class MoodStat {
        private String mood;
        private Integer count;
        private BigDecimal totalAmount;
        private BigDecimal avgAmount;
        private Double impulsiveRate;
    }
    
    @Data
    public static class MoodCategoryStat {
        private String mood;
        private String category;
        private Integer count;
        private Double impulsiveRate;
    }
    
    @Data
    public static class AmountBins {
        private Integer lowCount;
        private Integer mediumCount;
        private Integer highCount;
        private Double lowImpulsiveRate;
        private Double mediumImpulsiveRate;
        private Double highImpulsiveRate;
        private BigDecimal lowThreshold;
        private BigDecimal highThreshold;
    }
}
