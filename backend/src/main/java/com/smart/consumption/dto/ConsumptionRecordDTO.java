package com.smart.consumption.dto;

import lombok.Data;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ConsumptionRecordDTO {
    
    private Long id;
    
    @NotNull(message = "消费金额不能为空")
    @DecimalMin(value = "0.01", message = "消费金额必须大于0")
    private BigDecimal amount;
    
    @NotBlank(message = "消费品类不能为空")
    private String category;
    
    @NotNull(message = "是否计划内不能为空")
    private Boolean isPlanned;
    
    @NotBlank(message = "心情不能为空")
    private String mood;
    
    private String description;
    
    private LocalDateTime consumptionTime;
    
    private Boolean isImpulsive;
    
    private String predictionResult;
    
    private BigDecimal predictionConfidence;
    
    private String predictionReason;
    
    private LocalDateTime createdAt;
}
