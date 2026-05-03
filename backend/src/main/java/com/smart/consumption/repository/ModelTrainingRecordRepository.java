package com.smart.consumption.repository;

import com.smart.consumption.entity.ModelTrainingRecord;
import com.smart.consumption.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ModelTrainingRecordRepository extends JpaRepository<ModelTrainingRecord, Long> {
    
    List<ModelTrainingRecord> findByUserOrderByTrainingTimeDesc(User user);
    
    @Query("SELECT mtr FROM ModelTrainingRecord mtr WHERE mtr.user = :user ORDER BY mtr.trainingTime DESC")
    Optional<ModelTrainingRecord> findLatestByUser(@Param("user") User user);
    
    @Query("SELECT mtr FROM ModelTrainingRecord mtr WHERE mtr.user = :user ORDER BY mtr.trainingTime DESC")
    List<ModelTrainingRecord> findTop10ByUser(@Param("user") User user);
}
