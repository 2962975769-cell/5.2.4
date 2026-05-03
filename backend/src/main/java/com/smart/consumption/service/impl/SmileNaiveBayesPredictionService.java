package com.smart.consumption.service.impl;

import com.smart.consumption.dto.ConsumptionRecordDTO;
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
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SmileNaiveBayesPredictionService implements PredictionService {
    
    private static final Logger logger = LoggerFactory.getLogger(SmileNaiveBayesPredictionService.class);
    
    private final Map<Long, UserModel> userModels = new ConcurrentHashMap<>();
    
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
        
        double[] features = extractFeatures(record);
        
        if (userModel == null || userModel.model == null) {
            return predictWithHeuristic(record, features);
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
            result.setReason(buildReason(record, isImpulsive, userModel.featureImportance));
            result.setSuggestion(getSuggestion(record.getMood(), isImpulsive));
            
            logger.info("预测结果 - 用户: {}, 结果: {}, 置信度: {}", 
                user.getId(), result.getResult(), result.getConfidence());
            
        } catch (Exception e) {
            logger.error("模型预测出错，使用启发式规则", e);
            result = predictWithHeuristic(record, features);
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
            int n = labeledRecords.size();
            double[][] x = new double[n][];
            int[] y = new int[n];
            
            for (int i = 0; i < n; i++) {
                ConsumptionRecord record = labeledRecords.get(i);
                ConsumptionRecordDTO dto = convertToDTO(record);
                x[i] = extractFeatures(dto);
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
            
            userModels.put(user.getId(), userModel);
            
            logger.info("模型训练完成 - 用户: {}, 训练样本数: {}", user.getId(), n);
            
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
    
    private double[] extractFeatures(ConsumptionRecordDTO record) {
        double[] features = new double[8];
        
        features[0] = record.getAmount().doubleValue() / 100.0;
        features[1] = record.getIsPlanned() ? 0.0 : 1.0;
        
        int categoryIndex = CATEGORIES.indexOf(record.getCategory());
        features[2] = categoryIndex >= 0 ? categoryIndex : CATEGORIES.indexOf("其他");
        
        int moodIndex = MOODS.indexOf(record.getMood());
        features[3] = moodIndex >= 0 ? moodIndex : MOODS.indexOf("其他");
        
        features[4] = getMoodImpulsivityScore(record.getMood());
        features[5] = getCategoryImpulsivityScore(record.getCategory());
        features[6] = !record.getIsPlanned() && getMoodImpulsivityScore(record.getMood()) > 0.5 ? 1.0 : 0.0;
        features[7] = Math.log(features[0] + 1);
        
        return features;
    }
    
    private double getMoodImpulsivityScore(String mood) {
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
    
    private double getCategoryImpulsivityScore(String category) {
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
    
    private PredictionResultDTO predictWithHeuristic(ConsumptionRecordDTO record, double[] features) {
        PredictionResultDTO result = new PredictionResultDTO();
        
        boolean isPlanned = record.getIsPlanned();
        String mood = record.getMood();
        String category = record.getCategory();
        
        double impulsivityScore = 0.0;
        
        if (!isPlanned) {
            impulsivityScore += 0.4;
        }
        
        impulsivityScore += getMoodImpulsivityScore(mood) * 0.3;
        impulsivityScore += getCategoryImpulsivityScore(category) * 0.3;
        
        boolean isImpulsive = impulsivityScore > 0.5;
        double confidence = Math.abs(impulsivityScore - 0.5) + 0.5;
        confidence = Math.min(confidence, 0.95);
        
        result.setIsImpulsive(isImpulsive);
        result.setResult(isImpulsive ? "冲动消费" : "理性消费");
        result.setConfidence(BigDecimal.valueOf(confidence).setScale(4, RoundingMode.HALF_UP));
        result.setReason(buildHeuristicReason(record, impulsivityScore));
        result.setSuggestion(getSuggestion(mood, isImpulsive));
        
        logger.info("启发式预测 - 用户: {}, 结果: {}, 置信度: {}, 冲动分数: {}", 
            "未知", result.getResult(), result.getConfidence(), impulsivityScore);
        
        return result;
    }
    
    private String buildHeuristicReason(ConsumptionRecordDTO record, double impulsivityScore) {
        StringBuilder reason = new StringBuilder("基于启发式规则分析：\n");
        
        if (!record.getIsPlanned()) {
            reason.append("- 这是计划外消费\n");
        }
        
        double moodScore = getMoodImpulsivityScore(record.getMood());
        if (moodScore > 0.5) {
            reason.append("- 当前心情\"").append(record.getMood()).append("\"属于高冲动风险状态\n");
        }
        
        double categoryScore = getCategoryImpulsivityScore(record.getCategory());
        if (categoryScore > 0.5) {
            reason.append("- \"").append(record.getCategory()).append("\"品类冲动消费风险较高\n");
        }
        
        reason.append(String.format("综合冲动风险指数: %.2f", impulsivityScore));
        
        return reason.toString();
    }
    
    private String buildReason(ConsumptionRecordDTO record, boolean isImpulsive, Map<String, Double> featureImportance) {
        StringBuilder reason = new StringBuilder(isImpulsive ? "模型分析显示这可能是冲动消费：\n" : "模型分析显示这可能是理性消费：\n");
        
        if (!record.getIsPlanned()) {
            reason.append("- 计划外消费是主要因素\n");
        }
        
        reason.append("- 消费品类：").append(record.getCategory()).append("\n");
        reason.append("- 当时心情：").append(record.getMood());
        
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
    }
}
