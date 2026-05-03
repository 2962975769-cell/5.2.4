package com.smart.consumption.service;

import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.ModelTrainingRecord;
import com.smart.consumption.entity.User;
import com.smart.consumption.repository.ConsumptionRecordRepository;
import com.smart.consumption.repository.ModelTrainingRecordRepository;
import com.smart.consumption.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ModelTrainingService {
    
    private static final Logger logger = LoggerFactory.getLogger(ModelTrainingService.class);
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private ConsumptionRecordRepository consumptionRecordRepository;
    
    @Autowired
    private ModelTrainingRecordRepository modelTrainingRecordRepository;
    
    @Autowired
    private PredictionService predictionService;
    
    @Value("${model.training.min-data-threshold:10}")
    private int minDataThreshold;
    
    @Scheduled(cron = "${model.training.schedule:0 0 3 * * ?}")
    public void scheduledModelTraining() {
        logger.info("开始执行定时模型训练任务");
        
        List<User> users = userRepository.findAll();
        
        for (User user : users) {
            try {
                trainModelForUser(user);
            } catch (Exception e) {
                logger.error("为用户 {} 训练模型时出错", user.getId(), e);
            }
        }
        
        logger.info("定时模型训练任务完成");
    }
    
    @Transactional
    public void trainModelForUser(User user) {
        long labeledCount = consumptionRecordRepository.countLabeledRecords(user);
        
        logger.info("检查用户 {} 的训练数据: 已标记记录数 = {}", user.getId(), labeledCount);
        
        if (labeledCount < minDataThreshold) {
            logger.info("用户 {} 的标记数据不足，跳过模型训练（需要至少 {} 条记录）", 
                user.getId(), minDataThreshold);
            return;
        }
        
        List<ConsumptionRecord> labeledRecords = 
            consumptionRecordRepository.findLabeledRecordsForTraining(user);
        
        if (labeledRecords.isEmpty()) {
            logger.info("用户 {} 没有可用的训练数据", user.getId());
            return;
        }
        
        predictionService.trainModel(user, labeledRecords);
        
        ModelTrainingRecord trainingRecord = new ModelTrainingRecord();
        trainingRecord.setUser(user);
        trainingRecord.setTotalRecords((int) consumptionRecordRepository.countByUser(user));
        trainingRecord.setTrainingRecords(labeledRecords.size());
        trainingRecord.setTestRecords(Math.max(0, labeledRecords.size() / 10));
        trainingRecord.setModelDetails("NaiveBayes Classifier - Smile ML Library");
        
        modelTrainingRecordRepository.save(trainingRecord);
        
        logger.info("用户 {} 模型训练完成，训练样本数: {}", user.getId(), labeledRecords.size());
    }
    
    @Transactional(readOnly = true)
    public List<ModelTrainingRecord> getTrainingHistory(User user) {
        return modelTrainingRecordRepository.findByUserOrderByTrainingTimeDesc(user);
    }
    
    @Transactional(readOnly = true)
    public ModelTrainingRecord getLatestTrainingRecord(User user) {
        return modelTrainingRecordRepository.findLatestByUser(user).orElse(null);
    }
}
