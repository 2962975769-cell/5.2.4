package com.smart.consumption.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smart.consumption.dto.ApiResponse;
import com.smart.consumption.entity.ModelTrainingRecord;
import com.smart.consumption.entity.User;
import com.smart.consumption.entity.WeeklyReport;
import com.smart.consumption.service.ModelTrainingService;
import com.smart.consumption.service.UserService;
import com.smart.consumption.service.WeeklyReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    
    @Autowired
    private WeeklyReportService weeklyReportService;
    
    @Autowired
    private ModelTrainingService modelTrainingService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @PostMapping("/weekly/generate")
    public ApiResponse<Map<String, Object>> generateWeeklyReport(
            @RequestParam Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        
        return userService.findById(userId).map(user -> {
            LocalDate startDate = weekStart != null ? weekStart : LocalDate.now();
            
            WeeklyReport report = weeklyReportService.generateWeeklyReport(user, startDate);
            
            if (report == null) {
                return ApiResponse.error(400, "该时间段内没有消费记录，无法生成报告");
            }
            
            Map<String, Object> result = buildReportResponse(report);
            return ApiResponse.success("周报告生成成功", result);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/weekly/latest")
    public ApiResponse<Map<String, Object>> getLatestWeeklyReport(@RequestParam Long userId) {
        return userService.findById(userId).map(user -> {
            WeeklyReport report = weeklyReportService.getLatestReport(user);
            
            if (report == null) {
                return ApiResponse.error(404, "暂无周报告，请先生成报告");
            }
            
            Map<String, Object> result = buildReportResponse(report);
            return ApiResponse.success(result);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/weekly/list")
    public ApiResponse<List<WeeklyReport>> getWeeklyReports(@RequestParam Long userId) {
        return userService.findById(userId).map(user -> {
            List<WeeklyReport> reports = weeklyReportService.getReportsByUser(user);
            return ApiResponse.success(reports);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/training/history")
    public ApiResponse<List<ModelTrainingRecord>> getTrainingHistory(@RequestParam Long userId) {
        return userService.findById(userId).map(user -> {
            List<ModelTrainingRecord> history = modelTrainingService.getTrainingHistory(user);
            return ApiResponse.success(history);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @GetMapping("/training/latest")
    public ApiResponse<ModelTrainingRecord> getLatestTraining(@RequestParam Long userId) {
        return userService.findById(userId).map(user -> {
            ModelTrainingRecord record = modelTrainingService.getLatestTrainingRecord(user);
            if (record == null) {
                return ApiResponse.error(404, "暂无训练记录");
            }
            return ApiResponse.success(record);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @PostMapping("/training/trigger")
    public ApiResponse<String> triggerTraining(@RequestParam Long userId) {
        return userService.findById(userId).map(user -> {
            modelTrainingService.trainModelForUser(user);
            return ApiResponse.success("模型训练任务已触发", "训练完成");
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    private Map<String, Object> buildReportResponse(WeeklyReport report) {
        Map<String, Object> result = new HashMap<>();
        result.put("id", report.getId());
        result.put("startDate", report.getStartDate());
        result.put("endDate", report.getEndDate());
        result.put("weekNumber", report.getWeekNumber());
        result.put("totalAmount", report.getTotalAmount());
        result.put("totalRecords", report.getTotalRecords());
        result.put("impulsiveCount", report.getImpulsiveCount());
        result.put("impulsiveRate", report.getImpulsiveRate());
        result.put("suggestions", report.getSuggestions());
        result.put("insights", report.getInsights());
        
        try {
            if (report.getCategoryStats() != null) {
                result.put("categoryStats", objectMapper.readValue(report.getCategoryStats(), Object.class));
            }
            if (report.getMoodStats() != null) {
                result.put("moodStats", objectMapper.readValue(report.getMoodStats(), Object.class));
            }
            if (report.getMoodSensitiveScenarios() != null) {
                result.put("moodSensitiveScenarios", 
                    objectMapper.readValue(report.getMoodSensitiveScenarios(), Object.class));
            }
        } catch (JsonProcessingException e) {
            result.put("categoryStats", report.getCategoryStats());
            result.put("moodStats", report.getMoodStats());
            result.put("moodSensitiveScenarios", report.getMoodSensitiveScenarios());
        }
        
        result.put("createdAt", report.getCreatedAt());
        
        return result;
    }
}
