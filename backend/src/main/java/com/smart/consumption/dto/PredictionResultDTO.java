package com.smart.consumption.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class PredictionResultDTO {
    
    private Boolean isImpulsive;
    private String result;
    private BigDecimal confidence;
    private String reason;
    private String suggestion;
}
