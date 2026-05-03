package com.smart.consumption.service;

import com.smart.consumption.dto.ConsumptionRecordDTO;
import com.smart.consumption.dto.ConsumptionStatisticsDTO;
import com.smart.consumption.dto.PredictionResultDTO;
import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.User;

import java.util.List;

public interface PredictionService {
    
    PredictionResultDTO predict(User user, ConsumptionRecordDTO record);
    
    void trainModel(User user, List<ConsumptionRecord> labeledRecords);
    
    boolean hasModelForUser(User user);
    
    void clearModel(User user);
    
    ConsumptionStatisticsDTO calculateRecent7DaysStats(User user, List<ConsumptionRecord> records);
}
