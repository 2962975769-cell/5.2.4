package com.smart.consumption.controller;

import com.smart.consumption.dto.ApiResponse;
import com.smart.consumption.dto.ConsumptionRecordDTO;
import com.smart.consumption.dto.PredictionResultDTO;
import com.smart.consumption.entity.User;
import com.smart.consumption.service.ConsumptionRecordService;
import com.smart.consumption.service.PredictionService;
import com.smart.consumption.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/consumption")
public class ConsumptionController {
    
    @Autowired
    private ConsumptionRecordService consumptionRecordService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private PredictionService predictionService;
    
    @PostMapping
    public ApiResponse<ConsumptionRecordDTO> createRecord(
            @RequestParam Long userId,
            @Valid @RequestBody ConsumptionRecordDTO dto) {
        
        return userService.findById(userId).map(user -> {
            ConsumptionRecordDTO created = consumptionRecordService.createRecord(user, dto);
            return ApiResponse.success("消费记录创建成功", created);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/list")
    public ApiResponse<List<ConsumptionRecordDTO>> getRecords(
            @RequestParam Long userId) {
        
        return userService.findById(userId).map(user -> {
            List<ConsumptionRecordDTO> records = consumptionRecordService.getRecordsByUser(user);
            return ApiResponse.success(records);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/range")
    public ApiResponse<List<ConsumptionRecordDTO>> getRecordsByRange(
            @RequestParam Long userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        
        return userService.findById(userId).map(user -> {
            LocalDateTime start = startDate.atStartOfDay();
            LocalDateTime end = endDate.plusDays(1).atStartOfDay();
            List<ConsumptionRecordDTO> records = 
                consumptionRecordService.getRecordsByUserAndTimeRange(user, start, end);
            return ApiResponse.success(records);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/{id}")
    public ApiResponse<ConsumptionRecordDTO> getRecord(@PathVariable Long id) {
        return consumptionRecordService.getRecordById(id)
            .map(record -> ApiResponse.success(record))
            .orElse(ApiResponse.error(404, "消费记录不存在"));
    }
    
    @PutMapping("/{id}")
    public ApiResponse<ConsumptionRecordDTO> updateRecord(
            @PathVariable Long id,
            @RequestBody ConsumptionRecordDTO dto) {
        
        return consumptionRecordService.updateRecord(id, dto)
            .map(updated -> ApiResponse.success("消费记录更新成功", updated))
            .orElse(ApiResponse.error(404, "消费记录不存在"));
    }
    
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteRecord(@PathVariable Long id) {
        boolean deleted = consumptionRecordService.deleteRecord(id);
        if (deleted) {
            return ApiResponse.success("删除成功", null);
        }
        return ApiResponse.error(404, "消费记录不存在");
    }
    
    @PostMapping("/predict")
    public ApiResponse<PredictionResultDTO> predict(
            @RequestParam Long userId,
            @Valid @RequestBody ConsumptionRecordDTO dto) {
        
        return userService.findById(userId).map(user -> {
            PredictionResultDTO prediction = predictionService.predict(user, dto);
            return ApiResponse.success(prediction);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
}
