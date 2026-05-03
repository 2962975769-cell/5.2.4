package com.smart.consumption.controller;

import com.smart.consumption.dto.ApiResponse;
import com.smart.consumption.entity.User;
import com.smart.consumption.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    
    @Autowired
    private UserService userService;
    
    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody Map<String, String> params) {
        String openId = params.get("openId");
        String nickName = params.get("nickName");
        String avatarUrl = params.get("avatarUrl");
        
        if (openId == null || openId.isEmpty()) {
            return ApiResponse.error(400, "openId不能为空");
        }
        
        User user = userService.findByOpenId(openId).orElse(null);
        
        if (user == null) {
            user = userService.createUser(openId, nickName, avatarUrl);
        } else if (nickName != null || avatarUrl != null) {
            if (nickName != null) user.setNickName(nickName);
            if (avatarUrl != null) user.setAvatarUrl(avatarUrl);
            user = userService.updateUser(user);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("userId", user.getId());
        result.put("openId", user.getOpenId());
        result.put("nickName", user.getNickName());
        result.put("avatarUrl", user.getAvatarUrl());
        
        return ApiResponse.success("登录成功", result);
    }
    
    @GetMapping("/{id}")
    public ApiResponse<User> getUser(@PathVariable Long id) {
        return userService.findById(id)
            .map(user -> ApiResponse.success(user))
            .orElse(ApiResponse.error(404, "用户不存在"));
    }
    
    @PutMapping("/{id}")
    public ApiResponse<User> updateUser(@PathVariable Long id, @RequestBody User userUpdate) {
        return userService.findById(id).map(user -> {
            if (userUpdate.getNickName() != null) user.setNickName(userUpdate.getNickName());
            if (userUpdate.getAvatarUrl() != null) user.setAvatarUrl(userUpdate.getAvatarUrl());
            if (userUpdate.getPhone() != null) user.setPhone(userUpdate.getPhone());
            if (userUpdate.getPreferences() != null) user.setPreferences(userUpdate.getPreferences());
            
            User updated = userService.updateUser(user);
            return ApiResponse.success(updated);
        }).orElse(ApiResponse.error(404, "用户不存在"));
    }
}
