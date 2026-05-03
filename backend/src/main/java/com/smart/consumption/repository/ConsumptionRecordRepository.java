package com.smart.consumption.repository;

import com.smart.consumption.entity.ConsumptionRecord;
import com.smart.consumption.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ConsumptionRecordRepository extends JpaRepository<ConsumptionRecord, Long> {
    
    List<ConsumptionRecord> findByUserOrderByConsumptionTimeDesc(User user);
    
    @Query("SELECT cr FROM ConsumptionRecord cr WHERE cr.user = :user AND cr.consumptionTime BETWEEN :startTime AND :endTime ORDER BY cr.consumptionTime DESC")
    List<ConsumptionRecord> findByUserAndTimeRange(@Param("user") User user, 
                                                     @Param("startTime") LocalDateTime startTime, 
                                                     @Param("endTime") LocalDateTime endTime);
    
    @Query("SELECT cr FROM ConsumptionRecord cr WHERE cr.user = :user AND cr.isImpulsive IS NOT NULL ORDER BY cr.createdAt")
    List<ConsumptionRecord> findLabeledRecordsForTraining(@Param("user") User user);
    
    @Query("SELECT COUNT(cr) FROM ConsumptionRecord cr WHERE cr.user = :user AND cr.isImpulsive IS NOT NULL")
    long countLabeledRecords(@Param("user") User user);
    
    @Query("SELECT COUNT(cr) FROM ConsumptionRecord cr WHERE cr.user = :user")
    long countByUser(@Param("user") User user);
    
    @Query("SELECT COUNT(cr) FROM ConsumptionRecord cr WHERE cr.user = :user AND cr.isImpulsive = true")
    long countImpulsiveByUser(@Param("user") User user);
    
    @Query("SELECT cr.category, COUNT(cr), SUM(cr.amount) FROM ConsumptionRecord cr WHERE cr.user = :user GROUP BY cr.category")
    List<Object[]> countAndSumByCategory(@Param("user") User user);
    
    @Query("SELECT cr.mood, COUNT(cr), AVG(cr.amount) FROM ConsumptionRecord cr WHERE cr.user = :user GROUP BY cr.mood")
    List<Object[]> countAndAvgByMood(@Param("user") User user);
}
