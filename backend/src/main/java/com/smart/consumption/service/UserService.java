package com.smart.consumption.service;

import com.smart.consumption.entity.User;
import com.smart.consumption.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    @Transactional
    public User createUser(String openId, String nickName, String avatarUrl) {
        User user = new User();
        user.setOpenId(openId);
        user.setNickName(nickName);
        user.setAvatarUrl(avatarUrl);
        return userRepository.save(user);
    }
    
    @Transactional(readOnly = true)
    public Optional<User> findByOpenId(String openId) {
        return userRepository.findByOpenId(openId);
    }
    
    @Transactional(readOnly = true)
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }
    
    @Transactional
    public User updateUser(User user) {
        return userRepository.save(user);
    }
    
    @Transactional(readOnly = true)
    public boolean existsByOpenId(String openId) {
        return userRepository.existsByOpenId(openId);
    }
}
