package com.smart.consumption.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.User;
import com.smart.consumption.entity.WeeklyReport;
import com.smart.consumption.repository.ConsumptionRecordRepository;
import com.smart.consumption.repository.WeeklyReportRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.*;

@Service
public class WeeklyReportService {
    
    private static final Logger logger = LoggerFactory.getLogger(WeeklyReportService.class);
    
    @Autowired
    private ConsumptionRecordRepository consumptionRecordRepository;
    
    @Autowired
    private WeeklyReportRepository weeklyReportRepository;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @Scheduled(cron = "0 0 4 * * MON")
    public void scheduledWeeklyReportGeneration() {
        logger.info("开始执行定时周报告生成任务");
        
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusWeeks(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        
        logger.info("生成报告的时间范围: {} - {}", weekStart, weekEnd);
        
        // 这里需要遍历所有用户，但简化起见，实际应用中应该查询所有用户
        // 此处省略用户遍历逻辑，实际调用时应该为每个用户调用generateWeeklyReport
        
        logger.info("定时周报告生成任务完成");
    }
    
    @Transactional
    public WeeklyReport generateWeeklyReport(User user, LocalDate weekStartDate) {
        LocalDate weekStart = weekStartDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        
        WeekFields weekFields = WeekFields.of(Locale.getDefault());
        int weekNumber = weekStart.get(weekFields.weekOfWeekBasedYear());
        
        LocalDateTime startDateTime = weekStart.atStartOfDay();
        LocalDateTime endDateTime = weekEnd.plusDays(1).atStartOfDay();
        
        List<ConsumptionRecord> records = consumptionRecordRepository.findByUserAndTimeRange(
            user, startDateTime, endDateTime);
        
        if (records.isEmpty()) {
            logger.info("用户 {} 在 {} - {} 期间没有消费记录", user.getId(), weekStart, weekEnd);
            return null;
        }
        
        WeeklyReport report = new WeeklyReport();
        report.setUser(user);
        report.setStartDate(weekStart);
        report.setEndDate(weekEnd);
        report.setWeekNumber(weekNumber);
        report.setTotalRecords(records.size());
        
        BigDecimal totalAmount = records.stream()
            .map(ConsumptionRecord::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        report.setTotalAmount(totalAmount);
        
        long impulsiveCount = records.stream()
            .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
            .count();
        report.setImpulsiveCount((int) impulsiveCount);
        
        double impulsiveRate = records.size() > 0 ? (double) impulsiveCount / records.size() : 0.0;
        report.setImpulsiveRate(impulsiveRate);
        
        try {
            report.setCategoryStats(generateCategoryStats(records));
            report.setMoodStats(generateMoodStats(records));
            report.setMoodSensitiveScenarios(analyzeMoodSensitiveScenarios(records));
            report.setSuggestions(generateSuggestions(records, impulsiveRate));
            report.setInsights(generateInsights(records, totalAmount, impulsiveRate));
        } catch (JsonProcessingException e) {
            logger.error("生成报告统计数据时出错", e);
        }
        
        return weeklyReportRepository.save(report);
    }
    
    @Transactional(readOnly = true)
    public List<WeeklyReport> getReportsByUser(User user) {
        return weeklyReportRepository.findByUserOrderByCreatedAtDesc(user);
    }
    
    @Transactional(readOnly = true)
    public WeeklyReport getLatestReport(User user) {
        return weeklyReportRepository.findLatestByUser(user).orElse(null);
    }
    
    private String generateCategoryStats(List<ConsumptionRecord> records) throws JsonProcessingException {
        Map<String, Object> stats = new LinkedHashMap<>();
        
        Map<String, BigDecimal> categoryAmounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();
        
        for (ConsumptionRecord record : records) {
            String category = record.getCategory();
            categoryAmounts.merge(category, record.getAmount(), BigDecimal::add);
            categoryCounts.merge(category, 1, Integer::sum);
        }
        
        List<Map<String, Object>> categories = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : categoryAmounts.entrySet()) {
            Map<String, Object> cat = new LinkedHashMap<>();
            cat.put("category", entry.getKey());
            cat.put("amount", entry.getValue().setScale(2, RoundingMode.HALF_UP));
            cat.put("count", categoryCounts.get(entry.getKey()));
            categories.add(cat);
        }
        
        categories.sort((a, b) -> ((BigDecimal) b.get("amount")).compareTo((BigDecimal) a.get("amount")));
        stats.put("categories", categories);
        
        return objectMapper.writeValueAsString(stats);
    }
    
    private String generateMoodStats(List<ConsumptionRecord> records) throws JsonProcessingException {
        Map<String, Object> stats = new LinkedHashMap<>();
        
        Map<String, Integer> moodCounts = new HashMap<>();
        Map<String, BigDecimal> moodAmounts = new HashMap<>();
        
        for (ConsumptionRecord record : records) {
            String mood = record.getMood();
            moodCounts.merge(mood, 1, Integer::sum);
            moodAmounts.merge(mood, record.getAmount(), BigDecimal::add);
        }
        
        List<Map<String, Object>> moods = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : moodCounts.entrySet()) {
            Map<String, Object> mood = new LinkedHashMap<>();
            mood.put("mood", entry.getKey());
            mood.put("count", entry.getValue());
            mood.put("totalAmount", moodAmounts.get(entry.getKey()).setScale(2, RoundingMode.HALF_UP));
            int count = entry.getValue();
            if (count > 0) {
                mood.put("avgAmount", moodAmounts.get(entry.getKey())
                    .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP));
            }
            moods.add(mood);
        }
        
        moods.sort((a, b) -> ((Integer) b.get("count")).compareTo((Integer) a.get("count")));
        stats.put("moods", moods);
        
        return objectMapper.writeValueAsString(stats);
    }
    
    private String analyzeMoodSensitiveScenarios(List<ConsumptionRecord> records) throws JsonProcessingException {
        List<Map<String, Object>> scenarios = new ArrayList<>();
        
        Map<String, List<ConsumptionRecord>> moodRecords = new HashMap<>();
        for (ConsumptionRecord record : records) {
            moodRecords.computeIfAbsent(record.getMood(), k -> new ArrayList<>()).add(record);
        }
        
        for (Map.Entry<String, List<ConsumptionRecord>> entry : moodRecords.entrySet()) {
            String mood = entry.getKey();
            List<ConsumptionRecord> moodRecs = entry.getValue();
            
            long impulsiveCount = moodRecs.stream()
                .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                .count();
            
            double impulsiveRate = moodRecs.size() > 0 ? (double) impulsiveCount / moodRecs.size() : 0.0;
            
            if (impulsiveRate > 0.4) {
                Map<String, Object> scenario = new LinkedHashMap<>();
                scenario.put("mood", mood);
                scenario.put("totalRecords", moodRecs.size());
                scenario.put("impulsiveCount", impulsiveCount);
                scenario.put("impulsiveRate", impulsiveRate);
                
                Map<String, Integer> categoryCounts = new HashMap<>();
                for (ConsumptionRecord rec : moodRecs) {
                    if (rec.getIsImpulsive() != null && rec.getIsImpulsive()) {
                        categoryCounts.merge(rec.getCategory(), 1, Integer::sum);
                    }
                }
                
                List<Map.Entry<String, Integer>> topCategories = new ArrayList<>(categoryCounts.entrySet());
                topCategories.sort((a, b) -> b.getValue().compareTo(a.getValue()));
                
                if (!topCategories.isEmpty()) {
                    scenario.put("topCategory", topCategories.get(0).getKey());
                }
                
                scenarios.add(scenario);
            }
        }
        
        scenarios.sort((a, b) -> Double.compare((Double) b.get("impulsiveRate"), (Double) a.get("impulsiveRate")));
        
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scenarios", scenarios);
        
        return objectMapper.writeValueAsString(result);
    }
    
    private String generateSuggestions(List<ConsumptionRecord> records, double impulsiveRate) {
        StringBuilder suggestions = new StringBuilder();
        
        if (impulsiveRate > 0.5) {
            suggestions.append("本周您的冲动消费比例较高，建议您：\n");
            suggestions.append("1. 在心情波动较大时（如开心、疲惫、无聊时），尽量推迟消费决策\n");
            suggestions.append("2. 设置每日/每周消费限额，超限时提醒自己\n");
            suggestions.append("3. 购物前列清单，只买计划内的东西\n");
            suggestions.append("4. 尝试使用\"冷静期\"方法：想买的东西先放购物车，24小时后再决定\n");
        } else if (impulsiveRate > 0.2) {
            suggestions.append("本周您有一定比例的冲动消费，建议您：\n");
            suggestions.append("1. 注意观察自己在哪些情绪状态下更容易冲动消费\n");
            suggestions.append("2. 消费前多问自己几次：这是我真正需要的吗？\n");
        } else {
            suggestions.append("本周您的消费习惯很好，冲动消费比例很低！继续保持：\n");
            suggestions.append("1. 继续保持理性的消费决策\n");
            suggestions.append("2. 可以尝试记录每笔消费的原因，帮助您更好地了解自己的消费模式\n");
        }
        
        return suggestions.toString();
    }
    
    private String generateInsights(List<ConsumptionRecord> records, BigDecimal totalAmount, double impulsiveRate) {
        StringBuilder insights = new StringBuilder();
        
        insights.append("本周消费洞察：\n\n");
        insights.append("总消费金额：").append(totalAmount.setScale(2, RoundingMode.HALF_UP)).append(" 元\n");
        insights.append("消费笔数：").append(records.size()).append(" 笔\n");
        insights.append("冲动消费比例：").append(String.format("%.1f%%", impulsiveRate * 100)).append("\n\n");
        
        Map<String, Integer> moodCounts = new HashMap<>();
        for (ConsumptionRecord record : records) {
            moodCounts.merge(record.getMood(), 1, Integer::sum);
        }
        
        if (!moodCounts.isEmpty()) {
            String topMood = Collections.max(moodCounts.entrySet(), Map.Entry.comparingByValue()).getKey();
            insights.append("本周消费时最常见的心情是：").append(topMood).append("\n");
        }
        
        Map<String, Integer> categoryCounts = new HashMap<>();
        for (ConsumptionRecord record : records) {
            categoryCounts.merge(record.getCategory(), 1, Integer::sum);
        }
        
        if (!categoryCounts.isEmpty()) {
            String topCategory = Collections.max(categoryCounts.entrySet(), Map.Entry.comparingByValue()).getKey();
            insights.append("本周消费最多的品类是：").append(topCategory).append("\n");
        }
        
        return insights.toString();
    }
}
