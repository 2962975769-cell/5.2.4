package com.smart.consumption.service.impl;

import com.smart.consumption.dto.ConsumptionRecordDTO;
import com.smart.consumption.dto.ConsumptionStatisticsDTO;
import com.smart.consumption.dto.PredictionResultDTO;
import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.User;
import com.smart.consumption.service.PredictionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import smile.classification.NaiveBayes;
import smile.data.DataFrame;
import smile.data.formula.Formula;
import smile.data.vector.DoubleVector;
import smile.data.vector.IntVector;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class SmileNaiveBayesPredictionService implements PredictionService {
    
    private static final Logger logger = LoggerFactory.getLogger(SmileNaiveBayesPredictionService.class);
    
    private final Map<Long, UserModel> userModels = new ConcurrentHashMap<>();
    
    private static final int MAX_TRAINING_RECORDS = 100;
    private static final BigDecimal DEFAULT_LOW_THRESHOLD = new BigDecimal("50");
    private static final BigDecimal DEFAULT_HIGH_THRESHOLD = new BigDecimal("200");
    
    private static final List<String> CATEGORIES = Arrays.asList(
        "餐饮", "购物", "娱乐", "交通", "医疗", 
        "教育", "住房", "投资", "其他"
    );
    
    private static final List<String> MOODS = Arrays.asList(
        "开心", "疲惫", "焦虑", "无聊", "兴奋", 
        "愤怒", "平静", "悲伤", "其他"
    );
    
    private static final Map<String, String> SUGGESTIONS = new HashMap<>();
    
    static {
        SUGGESTIONS.put("开心", "开心时消费可能会超出预期，建议您先冷静一下，或者设置一个开心时的消费限额。");
        SUGGESTIONS.put("疲惫", "疲惫状态下容易做出冲动决策，建议您休息好后再考虑是否需要购买。");
        SUGGESTIONS.put("焦虑", "焦虑时可能会通过消费来缓解情绪，建议您尝试其他放松方式，如散步、听音乐。");
        SUGGESTIONS.put("无聊", "无聊时购物容易变成习惯，建议您找些其他事情来打发时间。");
        SUGGESTIONS.put("兴奋", "兴奋状态下容易冲动消费，建议您等兴奋劲过去后再决定是否购买。");
        SUGGESTIONS.put("愤怒", "愤怒时消费可能是发泄方式，建议您先冷静下来再做决定。");
        SUGGESTIONS.put("平静", "平静状态下的消费决策通常较为理性，继续保持！");
        SUGGESTIONS.put("悲伤", "悲伤时可能会通过消费寻求慰藉，建议您先处理好情绪再考虑购物。");
        SUGGESTIONS.put("其他", "建议您在消费前先问自己：这是我真正需要的吗？");
    }
    
    @Override
    public PredictionResultDTO predict(User user, ConsumptionRecordDTO record) {
        PredictionResultDTO result = new PredictionResultDTO();
        UserModel userModel = userModels.get(user.getId());
        
        double[] features = extractFeatures(record, userModel);
        
        if (userModel == null || userModel.model == null) {
            return predictWithHeuristic(record, features, userModel);
        }
        
        try {
            int prediction = userModel.model.predict(features);
            double[] posteriori = new double[2];
            userModel.model.predict(features, posteriori);
            
            boolean isImpulsive = prediction == 1;
            double confidence = posteriori[prediction];
            
            result.setIsImpulsive(isImpulsive);
            result.setResult(isImpulsive ? "冲动消费" : "理性消费");
            result.setConfidence(BigDecimal.valueOf(confidence).setScale(4, RoundingMode.HALF_UP));
            result.setReason(buildReason(record, isImpulsive, userModel));
            result.setSuggestion(getSuggestion(record.getMood(), isImpulsive));
            
            logger.info("预测结果 - 用户: {}, 结果: {}, 置信度: {}", 
                user.getId(), result.getResult(), result.getConfidence());
            
        } catch (Exception e) {
            logger.error("模型预测出错，使用启发式规则", e);
            result = predictWithHeuristic(record, features, userModel);
        }
        
        return result;
    }
    
    @Override
    public void trainModel(User user, List<ConsumptionRecord> labeledRecords) {
        if (labeledRecords == null || labeledRecords.size() < 10) {
            logger.warn("训练数据不足，用户: {}, 记录数: {}", user.getId(), 
                labeledRecords == null ? 0 : labeledRecords.size());
            return;
        }
        
        try {
            List<ConsumptionRecord> recentRecords = filterRecentRecords(labeledRecords);
            
            Map<String, Double> personalizedMoodMap = calculatePersonalizedMoodImpulsivity(recentRecords);
            Map<String, Double> personalizedCategoryMap = calculatePersonalizedCategoryImpulsivity(recentRecords);
            AmountThresholds thresholds = calculateAmountThresholds(recentRecords);
            
            int n = recentRecords.size();
            double[][] x = new double[n][];
            int[] y = new int[n];
            
            UserModel tempModel = new UserModel();
            tempModel.personalizedMoodImpulsivityMap = personalizedMoodMap;
            tempModel.personalizedCategoryImpulsivityMap = personalizedCategoryMap;
            tempModel.amountThresholds = thresholds;
            
            for (int i = 0; i < n; i++) {
                ConsumptionRecord record = recentRecords.get(i);
                ConsumptionRecordDTO dto = convertToDTO(record);
                x[i] = extractFeatures(dto, tempModel);
                y[i] = record.getIsImpulsive() != null && record.getIsImpulsive() ? 1 : 0;
            }
            
            Map<String, Double> featureImportance = calculateFeatureImportance(x, y);
            
            Formula formula = Formula.lhs("class");
            DataFrame df = createDataFrame(x, y);
            
            NaiveBayes model = NaiveBayes.fit(formula, df, 2);
            
            UserModel userModel = new UserModel();
            userModel.model = model;
            userModel.trainingCount = n;
            userModel.featureImportance = featureImportance;
            userModel.lastTrainingTime = new Date();
            userModel.personalizedMoodImpulsivityMap = personalizedMoodMap;
            userModel.personalizedCategoryImpulsivityMap = personalizedCategoryMap;
            userModel.amountThresholds = thresholds;
            
            userModels.put(user.getId(), userModel);
            
            logger.info("模型训练完成 - 用户: {}, 训练样本数: {}, 心情映射: {}, 品类映射: {}, 金额阈值: {}/{}", 
                user.getId(), n, 
                personalizedMoodMap, personalizedCategoryMap,
                thresholds.getLowThreshold(), thresholds.getHighThreshold());
            
        } catch (Exception e) {
            logger.error("模型训练失败", e);
        }
    }
    
    @Override
    public boolean hasModelForUser(User user) {
        UserModel model = userModels.get(user.getId());
        return model != null && model.model != null;
    }
    
    @Override
    public void clearModel(User user) {
        userModels.remove(user.getId());
    }
    
    public ConsumptionStatisticsDTO calculateRecent7DaysStats(User user, List<ConsumptionRecord> records) {
        if (records == null || records.isEmpty()) {
            return null;
        }
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime sevenDaysAgo = now.minusDays(7);
        
        List<ConsumptionRecord> recent7Days = records.stream()
            .filter(r -> r.getConsumptionTime() != null && 
                !r.getConsumptionTime().isBefore(sevenDaysAgo))
            .collect(Collectors.toList());
        
        if (recent7Days.isEmpty()) {
            return null;
        }
        
        ConsumptionStatisticsDTO stats = new ConsumptionStatisticsDTO();
        stats.setTotalRecords(recent7Days.size());
        
        BigDecimal totalAmount = recent7Days.stream()
            .map(ConsumptionRecord::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.setTotalAmount(totalAmount);
        
        long impulsiveCount = recent7Days.stream()
            .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
            .count();
        stats.setImpulsiveCount((int) impulsiveCount);
        stats.setImpulsiveRate((double) impulsiveCount / recent7Days.size());
        
        stats.setCategoryStats(calculateCategoryStats(recent7Days));
        stats.setMoodStats(calculateMoodStats(recent7Days));
        stats.setMoodCategoryStats(calculateMoodCategoryStats(recent7Days));
        
        stats.setPersonalizedMoodImpulsivityMap(calculatePersonalizedMoodImpulsivity(recent7Days));
        stats.setPersonalizedCategoryImpulsivityMap(calculatePersonalizedCategoryImpulsivity(recent7Days));
        stats.setAmountBins(calculateAmountBins(recent7Days));
        
        return stats;
    }
    
    private List<ConsumptionRecord> filterRecentRecords(List<ConsumptionRecord> records) {
        List<ConsumptionRecord> sortedRecords = records.stream()
            .sorted(Comparator.comparing(ConsumptionRecord::getConsumptionTime).reversed())
            .collect(Collectors.toList());
        
        if (sortedRecords.size() <= MAX_TRAINING_RECORDS) {
            return sortedRecords;
        }
        
        return sortedRecords.subList(0, MAX_TRAINING_RECORDS);
    }
    
    private double[] extractFeatures(ConsumptionRecordDTO record, UserModel userModel) {
        double[] features = new double[10];
        
        int amountBin = getAmountBin(record.getAmount(), userModel);
        features[0] = amountBin;
        
        features[1] = record.getIsPlanned() ? 0.0 : 1.0;
        
        int categoryIndex = CATEGORIES.indexOf(record.getCategory());
        features[2] = categoryIndex >= 0 ? categoryIndex : CATEGORIES.indexOf("其他");
        
        int moodIndex = MOODS.indexOf(record.getMood());
        features[3] = moodIndex >= 0 ? moodIndex : MOODS.indexOf("其他");
        
        double moodScore = getPersonalizedMoodImpulsivityScore(record.getMood(), userModel);
        features[4] = moodScore;
        
        double categoryScore = getPersonalizedCategoryImpulsivityScore(record.getCategory(), userModel);
        features[5] = categoryScore;
        
        features[6] = !record.getIsPlanned() && moodScore > 0.5 ? 1.0 : 0.0;
        
        features[7] = !record.getIsPlanned() && categoryScore > 0.5 ? 1.0 : 0.0;
        
        features[8] = (moodScore + categoryScore) / 2.0;
        
        double amountValue = record.getAmount().doubleValue();
        features[9] = Math.log(amountValue + 1) / 10.0;
        
        return features;
    }
    
    private int getAmountBin(BigDecimal amount, UserModel userModel) {
        if (userModel == null || userModel.amountThresholds == null) {
            return getDefaultAmountBin(amount);
        }
        return getAmountBinByThresholds(amount, userModel.amountThresholds);
    }
    
    private int getDefaultAmountBin(BigDecimal amount) {
        if (amount.compareTo(DEFAULT_LOW_THRESHOLD) <= 0) {
            return 0;
        } else if (amount.compareTo(DEFAULT_HIGH_THRESHOLD) <= 0) {
            return 1;
        } else {
            return 2;
        }
    }
    
    private int getAmountBinByThresholds(BigDecimal amount, AmountThresholds thresholds) {
        if (amount.compareTo(thresholds.getLowThreshold()) <= 0) {
            return 0;
        } else if (amount.compareTo(thresholds.getHighThreshold()) <= 0) {
            return 1;
        } else {
            return 2;
        }
    }
    
    private double getPersonalizedMoodImpulsivityScore(String mood, UserModel userModel) {
        if (userModel == null || userModel.personalizedMoodImpulsivityMap == null) {
            return getDefaultMoodImpulsivityScore(mood);
        }
        
        Double score = userModel.personalizedMoodImpulsivityMap.get(mood);
        if (score == null) {
            return 0.5;
        }
        return score;
    }
    
    private double getPersonalizedCategoryImpulsivityScore(String category, UserModel userModel) {
        if (userModel == null || userModel.personalizedCategoryImpulsivityMap == null) {
            return getDefaultCategoryImpulsivityScore(category);
        }
        
        Double score = userModel.personalizedCategoryImpulsivityMap.get(category);
        if (score == null) {
            return 0.5;
        }
        return score;
    }
    
    private double getDefaultMoodImpulsivityScore(String mood) {
        switch (mood) {
            case "兴奋": return 0.9;
            case "开心": return 0.7;
            case "无聊": return 0.8;
            case "焦虑": return 0.7;
            case "疲惫": return 0.6;
            case "愤怒": return 0.8;
            case "悲伤": return 0.6;
            case "平静": return 0.1;
            default: return 0.5;
        }
    }
    
    private double getDefaultCategoryImpulsivityScore(String category) {
        switch (category) {
            case "娱乐": return 0.7;
            case "购物": return 0.8;
            case "餐饮": return 0.5;
            case "交通": return 0.2;
            case "医疗": return 0.1;
            case "教育": return 0.2;
            case "住房": return 0.1;
            case "投资": return 0.3;
            default: return 0.5;
        }
    }
    
    private Map<String, Double> calculatePersonalizedMoodImpulsivity(List<ConsumptionRecord> records) {
        Map<String, Double> result = new HashMap<>();
        
        Map<String, List<ConsumptionRecord>> moodGroups = records.stream()
            .collect(Collectors.groupingBy(ConsumptionRecord::getMood));
        
        for (Map.Entry<String, List<ConsumptionRecord>> entry : moodGroups.entrySet()) {
            String mood = entry.getKey();
            List<ConsumptionRecord> moodRecords = entry.getValue();
            
            long impulsiveCount = moodRecords.stream()
                .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                .count();
            
            double impulsiveRate = (double) impulsiveCount / moodRecords.size();
            
            double minRate = 0.1;
            double maxRate = 0.9;
            double normalizedRate = minRate + (maxRate - minRate) * impulsiveRate;
            
            result.put(mood, normalizedRate);
        }
        
        for (String mood : MOODS) {
            if (!result.containsKey(mood)) {
                result.put(mood, getDefaultMoodImpulsivityScore(mood));
            }
        }
        
        return result;
    }
    
    private Map<String, Double> calculatePersonalizedCategoryImpulsivity(List<ConsumptionRecord> records) {
        Map<String, Double> result = new HashMap<>();
        
        Map<String, List<ConsumptionRecord>> categoryGroups = records.stream()
            .collect(Collectors.groupingBy(ConsumptionRecord::getCategory));
        
        for (Map.Entry<String, List<ConsumptionRecord>> entry : categoryGroups.entrySet()) {
            String category = entry.getKey();
            List<ConsumptionRecord> categoryRecords = entry.getValue();
            
            long impulsiveCount = categoryRecords.stream()
                .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                .count();
            
            double impulsiveRate = (double) impulsiveCount / categoryRecords.size();
            
            double minRate = 0.1;
            double maxRate = 0.9;
            double normalizedRate = minRate + (maxRate - minRate) * impulsiveRate;
            
            result.put(category, normalizedRate);
        }
        
        for (String category : CATEGORIES) {
            if (!result.containsKey(category)) {
                result.put(category, getDefaultCategoryImpulsivityScore(category));
            }
        }
        
        return result;
    }
    
    private AmountThresholds calculateAmountThresholds(List<ConsumptionRecord> records) {
        AmountThresholds thresholds = new AmountThresholds();
        
        if (records == null || records.size() < 5) {
            thresholds.setLowThreshold(DEFAULT_LOW_THRESHOLD);
            thresholds.setHighThreshold(DEFAULT_HIGH_THRESHOLD);
            return thresholds;
        }
        
        List<BigDecimal> amounts = records.stream()
            .map(ConsumptionRecord::getAmount)
            .sorted()
            .collect(Collectors.toList());
        
        int n = amounts.size();
        BigDecimal lowThreshold = amounts.get((int) (n * 0.33));
        BigDecimal highThreshold = amounts.get((int) (n * 0.67));
        
        if (lowThreshold.compareTo(new BigDecimal("20")) < 0) {
            lowThreshold = new BigDecimal("20");
        }
        if (highThreshold.compareTo(new BigDecimal("100")) < 0) {
            highThreshold = new BigDecimal("100");
        }
        
        thresholds.setLowThreshold(lowThreshold);
        thresholds.setHighThreshold(highThreshold);
        
        return thresholds;
    }
    
    private List<ConsumptionStatisticsDTO.CategoryStat> calculateCategoryStats(List<ConsumptionRecord> records) {
        Map<String, List<ConsumptionRecord>> categoryGroups = records.stream()
            .collect(Collectors.groupingBy(ConsumptionRecord::getCategory));
        
        List<ConsumptionStatisticsDTO.CategoryStat> stats = new ArrayList<>();
        
        for (Map.Entry<String, List<ConsumptionRecord>> entry : categoryGroups.entrySet()) {
            ConsumptionStatisticsDTO.CategoryStat stat = new ConsumptionStatisticsDTO.CategoryStat();
            stat.setCategory(entry.getKey());
            stat.setCount(entry.getValue().size());
            
            BigDecimal amount = entry.getValue().stream()
                .map(ConsumptionRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            stat.setAmount(amount);
            
            long impulsiveCount = entry.getValue().stream()
                .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                .count();
            stat.setImpulsiveRate((double) impulsiveCount / entry.getValue().size());
            
            stats.add(stat);
        }
        
        stats.sort(Comparator.comparingInt(ConsumptionStatisticsDTO.CategoryStat::getCount).reversed());
        return stats;
    }
    
    private List<ConsumptionStatisticsDTO.MoodStat> calculateMoodStats(List<ConsumptionRecord> records) {
        Map<String, List<ConsumptionRecord>> moodGroups = records.stream()
            .collect(Collectors.groupingBy(ConsumptionRecord::getMood));
        
        List<ConsumptionStatisticsDTO.MoodStat> stats = new ArrayList<>();
        
        for (Map.Entry<String, List<ConsumptionRecord>> entry : moodGroups.entrySet()) {
            ConsumptionStatisticsDTO.MoodStat stat = new ConsumptionStatisticsDTO.MoodStat();
            stat.setMood(entry.getKey());
            stat.setCount(entry.getValue().size());
            
            BigDecimal totalAmount = entry.getValue().stream()
                .map(ConsumptionRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            stat.setTotalAmount(totalAmount);
            
            BigDecimal avgAmount = totalAmount.divide(
                BigDecimal.valueOf(entry.getValue().size()), 2, RoundingMode.HALF_UP);
            stat.setAvgAmount(avgAmount);
            
            long impulsiveCount = entry.getValue().stream()
                .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                .count();
            stat.setImpulsiveRate((double) impulsiveCount / entry.getValue().size());
            
            stats.add(stat);
        }
        
        stats.sort(Comparator.comparingInt(ConsumptionStatisticsDTO.MoodStat::getCount).reversed());
        return stats;
    }
    
    private List<ConsumptionStatisticsDTO.MoodCategoryStat> calculateMoodCategoryStats(List<ConsumptionRecord> records) {
        Map<String, Map<String, List<ConsumptionRecord>>> moodCategoryGroups = records.stream()
            .collect(Collectors.groupingBy(
                ConsumptionRecord::getMood,
                Collectors.groupingBy(ConsumptionRecord::getCategory)
            ));
        
        List<ConsumptionStatisticsDTO.MoodCategoryStat> stats = new ArrayList<>();
        
        for (Map.Entry<String, Map<String, List<ConsumptionRecord>>> moodEntry : moodCategoryGroups.entrySet()) {
            String mood = moodEntry.getKey();
            
            for (Map.Entry<String, List<ConsumptionRecord>> categoryEntry : moodEntry.getValue().entrySet()) {
                ConsumptionStatisticsDTO.MoodCategoryStat stat = new ConsumptionStatisticsDTO.MoodCategoryStat();
                stat.setMood(mood);
                stat.setCategory(categoryEntry.getKey());
                stat.setCount(categoryEntry.getValue().size());
                
                long impulsiveCount = categoryEntry.getValue().stream()
                    .filter(r -> r.getIsImpulsive() != null && r.getIsImpulsive())
                    .count();
                stat.setImpulsiveRate((double) impulsiveCount / categoryEntry.getValue().size());
                
                stats.add(stat);
            }
        }
        
        stats.sort(Comparator.comparingInt(ConsumptionStatisticsDTO.MoodCategoryStat::getCount).reversed());
        return stats;
    }
    
    private ConsumptionStatisticsDTO.AmountBins calculateAmountBins(List<ConsumptionRecord> records) {
        if (records == null || records.isEmpty()) {
            return null;
        }
        
        AmountThresholds thresholds = calculateAmountThresholds(records);
        
        int lowCount = 0, mediumCount = 0, highCount = 0;
        int lowImpulsive = 0, mediumImpulsive = 0, highImpulsive = 0;
        
        for (ConsumptionRecord record : records) {
            int bin = getAmountBinByThresholds(record.getAmount(), thresholds);
            boolean isImpulsive = record.getIsImpulsive() != null && record.getIsImpulsive();
            
            switch (bin) {
                case 0:
                    lowCount++;
                    if (isImpulsive) lowImpulsive++;
                    break;
                case 1:
                    mediumCount++;
                    if (isImpulsive) mediumImpulsive++;
                    break;
                case 2:
                    highCount++;
                    if (isImpulsive) highImpulsive++;
                    break;
            }
        }
        
        ConsumptionStatisticsDTO.AmountBins bins = new ConsumptionStatisticsDTO.AmountBins();
        bins.setLowCount(lowCount);
        bins.setMediumCount(mediumCount);
        bins.setHighCount(highCount);
        
        bins.setLowImpulsiveRate(lowCount > 0 ? (double) lowImpulsive / lowCount : 0.0);
        bins.setMediumImpulsiveRate(mediumCount > 0 ? (double) mediumImpulsive / mediumCount : 0.0);
        bins.setHighImpulsiveRate(highCount > 0 ? (double) highImpulsive / highCount : 0.0);
        
        bins.setLowThreshold(thresholds.getLowThreshold());
        bins.setHighThreshold(thresholds.getHighThreshold());
        
        return bins;
    }
    
    private PredictionResultDTO predictWithHeuristic(ConsumptionRecordDTO record, double[] features, UserModel userModel) {
        PredictionResultDTO result = new PredictionResultDTO();
        
        boolean isPlanned = record.getIsPlanned();
        String mood = record.getMood();
        String category = record.getCategory();
        
        double impulsivityScore = 0.0;
        
        if (!isPlanned) {
            impulsivityScore += 0.4;
        }
        
        double moodScore = getPersonalizedMoodImpulsivityScore(mood, userModel);
        double categoryScore = getPersonalizedCategoryImpulsivityScore(category, userModel);
        
        impulsivityScore += moodScore * 0.3;
        impulsivityScore += categoryScore * 0.3;
        
        boolean isImpulsive = impulsivityScore > 0.5;
        double confidence = Math.abs(impulsivityScore - 0.5) + 0.5;
        confidence = Math.min(confidence, 0.95);
        
        result.setIsImpulsive(isImpulsive);
        result.setResult(isImpulsive ? "冲动消费" : "理性消费");
        result.setConfidence(BigDecimal.valueOf(confidence).setScale(4, RoundingMode.HALF_UP));
        result.setReason(buildHeuristicReason(record, impulsivityScore, userModel));
        result.setSuggestion(getSuggestion(mood, isImpulsive));
        
        logger.info("启发式预测 - 用户: {}, 结果: {}, 置信度: {}, 冲动分数: {}, 心情分数: {}, 品类分数: {}", 
            "未知", result.getResult(), result.getConfidence(), impulsivityScore, moodScore, categoryScore);
        
        return result;
    }
    
    private String buildHeuristicReason(ConsumptionRecordDTO record, double impulsivityScore, UserModel userModel) {
        StringBuilder reason = new StringBuilder("基于启发式规则分析：\n");
        
        if (!record.getIsPlanned()) {
            reason.append("- 这是计划外消费\n");
        }
        
        double moodScore = getPersonalizedMoodImpulsivityScore(record.getMood(), userModel);
        if (moodScore > 0.5) {
            reason.append("- 当前心情\"").append(record.getMood())
                .append("\"属于高冲动风险状态 (得分: ").append(String.format("%.2f", moodScore)).append(")\n");
        }
        
        double categoryScore = getPersonalizedCategoryImpulsivityScore(record.getCategory(), userModel);
        if (categoryScore > 0.5) {
            reason.append("- \"").append(record.getCategory())
                .append("\"品类冲动消费风险较高 (得分: ").append(String.format("%.2f", categoryScore)).append(")\n");
        }
        
        reason.append(String.format("综合冲动风险指数: %.2f", impulsivityScore));
        
        if (userModel != null) {
            reason.append("\n\n注：使用您的个性化冲动风险映射表进行分析");
        }
        
        return reason.toString();
    }
    
    private String buildReason(ConsumptionRecordDTO record, boolean isImpulsive, UserModel userModel) {
        StringBuilder reason = new StringBuilder(isImpulsive ? "模型分析显示这可能是冲动消费：\n" : "模型分析显示这可能是理性消费：\n");
        
        if (!record.getIsPlanned()) {
            reason.append("- 计划外消费是主要因素\n");
        }
        
        reason.append("- 消费品类：").append(record.getCategory()).append("\n");
        reason.append("- 当时心情：").append(record.getMood());
        
        if (userModel != null && userModel.personalizedMoodImpulsivityMap != null) {
            reason.append("\n- 基于您的个性化消费模式进行分析");
        }
        
        return reason.toString();
    }
    
    private String getSuggestion(String mood, boolean isImpulsive) {
        if (!isImpulsive) {
            return "这次消费看起来很理性，继续保持良好的消费习惯！";
        }
        return SUGGESTIONS.getOrDefault(mood, SUGGESTIONS.get("其他"));
    }
    
    private DataFrame createDataFrame(double[][] x, int[] y) {
        int n = x.length;
        int p = x[0].length;
        
        DoubleVector[] vectors = new DoubleVector[p];
        for (int j = 0; j < p; j++) {
            double[] col = new double[n];
            for (int i = 0; i < n; i++) {
                col[i] = x[i][j];
            }
            vectors[j] = DoubleVector.of("f" + j, col);
        }
        
        IntVector labelVector = IntVector.of("class", y);
        
        DataFrame df = DataFrame.of(vectors);
        df = df.merge(labelVector);
        
        return df;
    }
    
    private Map<String, Double> calculateFeatureImportance(double[][] x, int[] y) {
        Map<String, Double> importance = new LinkedHashMap<>();
        
        int n = x.length;
        int p = x[0].length;
        
        for (int j = 0; j < p; j++) {
            double sumImpulsive = 0.0;
            double sumRational = 0.0;
            int countImpulsive = 0;
            int countRational = 0;
            
            for (int i = 0; i < n; i++) {
                if (y[i] == 1) {
                    sumImpulsive += x[i][j];
                    countImpulsive++;
                } else {
                    sumRational += x[i][j];
                    countRational++;
                }
            }
            
            double avgImpulsive = countImpulsive > 0 ? sumImpulsive / countImpulsive : 0;
            double avgRational = countRational > 0 ? sumRational / countRational : 0;
            
            importance.put("feature_" + j, Math.abs(avgImpulsive - avgRational));
        }
        
        return importance;
    }
    
    private ConsumptionRecordDTO convertToDTO(ConsumptionRecord record) {
        ConsumptionRecordDTO dto = new ConsumptionRecordDTO();
        dto.setId(record.getId());
        dto.setAmount(record.getAmount());
        dto.setCategory(record.getCategory());
        dto.setIsPlanned(record.getIsPlanned());
        dto.setMood(record.getMood());
        dto.setDescription(record.getDescription());
        dto.setConsumptionTime(record.getConsumptionTime());
        dto.setIsImpulsive(record.getIsImpulsive());
        return dto;
    }
    
    private static class UserModel {
        NaiveBayes model;
        int trainingCount;
        Map<String, Double> featureImportance;
        Date lastTrainingTime;
        Map<String, Double> personalizedMoodImpulsivityMap;
        Map<String, Double> personalizedCategoryImpulsivityMap;
        AmountThresholds amountThresholds;
    }
    
    private static class AmountThresholds {
        private BigDecimal lowThreshold;
        private BigDecimal highThreshold;
        
        public BigDecimal getLowThreshold() {
            return lowThreshold;
        }
        
        public void setLowThreshold(BigDecimal lowThreshold) {
            this.lowThreshold = lowThreshold;
        }
        
        public BigDecimal getHighThreshold() {
            return highThreshold;
        }
        
        public void setHighThreshold(BigDecimal highThreshold) {
            this.highThreshold = highThreshold;
        }
    }
}
