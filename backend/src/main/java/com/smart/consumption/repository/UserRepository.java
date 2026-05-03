package com.smart.consumption.repository;

import com.smart.consumption.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByOpenId(String openId);
    
    boolean existsByOpenId(String openId);
}
