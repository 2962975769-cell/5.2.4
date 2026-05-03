package com.smart.consumption.repository;

import com.smart.consumption.entity.User;
import com.smart.consumption.entity.WeeklyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface WeeklyReportRepository extends JpaRepository<WeeklyReport, Long> {
    
    List<WeeklyReport> findByUserOrderByCreatedAtDesc(User user);
    
    @Query("SELECT wr FROM WeeklyReport wr WHERE wr.user = :user AND wr.startDate <= :date AND wr.endDate >= :date")
    Optional<WeeklyReport> findByUserAndDate(@Param("user") User user, @Param("date") LocalDate date);
    
    @Query("SELECT wr FROM WeeklyReport wr WHERE wr.user = :user ORDER BY wr.createdAt DESC")
    Optional<WeeklyReport> findLatestByUser(@Param("user") User user);
}
