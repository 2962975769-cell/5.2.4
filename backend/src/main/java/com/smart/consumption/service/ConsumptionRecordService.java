package com.smart.consumption.service;

import com.smart.consumption.dto.ConsumptionRecordDTO;
import com.smart.consumption.dto.PredictionResultDTO;
import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.User;
import com.smart.consumption.repository.ConsumptionRecordRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ConsumptionRecordService {
    
    @Autowired
    private ConsumptionRecordRepository consumptionRecordRepository;
    
    @Autowired
    private PredictionService predictionService;
    
    @Transactional
    public ConsumptionRecordDTO createRecord(User user, ConsumptionRecordDTO dto) {
        ConsumptionRecord record = new ConsumptionRecord();
        BeanUtils.copyProperties(dto, record, "id", "createdAt", "predictionResult", "predictionConfidence", "predictionReason");
        record.setUser(user);
        
        PredictionResultDTO prediction = predictionService.predict(user, dto);
        record.setPredictionResult(prediction.getResult());
        record.setPredictionConfidence(prediction.getConfidence());
        record.setPredictionReason(prediction.getReason());
        
        if (dto.getIsImpulsive() == null) {
            record.setIsImpulsive(prediction.getIsImpulsive());
        }
        
        ConsumptionRecord saved = consumptionRecordRepository.save(record);
        
        return convertToDTO(saved);
    }
    
    @Transactional(readOnly = true)
    public List<ConsumptionRecordDTO> getRecordsByUser(User user) {
        List<ConsumptionRecord> records = consumptionRecordRepository.findByUserOrderByConsumptionTimeDesc(user);
        return records.stream().map(this::convertToDTO).collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<ConsumptionRecordDTO> getRecordsByUserAndTimeRange(User user, LocalDateTime startTime, LocalDateTime endTime) {
        List<ConsumptionRecord> records = consumptionRecordRepository.findByUserAndTimeRange(user, startTime, endTime);
        return records.stream().map(this::convertToDTO).collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public Optional<ConsumptionRecordDTO> getRecordById(Long id) {
        return consumptionRecordRepository.findById(id).map(this::convertToDTO);
    }
    
    @Transactional
    public Optional<ConsumptionRecordDTO> updateRecord(Long id, ConsumptionRecordDTO dto) {
        return consumptionRecordRepository.findById(id).map(record -> {
            if (dto.getAmount() != null) record.setAmount(dto.getAmount());
            if (dto.getCategory() != null) record.setCategory(dto.getCategory());
            if (dto.getIsPlanned() != null) record.setIsPlanned(dto.getIsPlanned());
            if (dto.getMood() != null) record.setMood(dto.getMood());
            if (dto.getDescription() != null) record.setDescription(dto.getDescription());
            if (dto.getConsumptionTime() != null) record.setConsumptionTime(dto.getConsumptionTime());
            if (dto.getIsImpulsive() != null) record.setIsImpulsive(dto.getIsImpulsive());
            
            ConsumptionRecord updated = consumptionRecordRepository.save(record);
            return convertToDTO(updated);
        });
    }
    
    @Transactional
    public boolean deleteRecord(Long id) {
        if (consumptionRecordRepository.existsById(id)) {
            consumptionRecordRepository.deleteById(id);
            return true;
        }
        return false;
    }
    
    private ConsumptionRecordDTO convertToDTO(ConsumptionRecord record) {
        ConsumptionRecordDTO dto = new ConsumptionRecordDTO();
        BeanUtils.copyProperties(record, dto);
        dto.setIsPlanned(record.getIsPlanned());
        dto.setIsImpulsive(record.getIsImpulsive());
        return dto;
    }
}
