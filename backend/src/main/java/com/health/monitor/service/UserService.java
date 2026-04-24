package com.health.monitor.service;

import com.health.monitor.dto.LoginDTO;
import com.health.monitor.dto.RegisterDTO;
import com.health.monitor.entity.User;
import com.health.monitor.vo.LoginVO;

public interface UserService {
    LoginVO register(RegisterDTO dto);
    LoginVO login(LoginDTO dto);
    User getById(Long id);
    User updateProfile(Long userId, User user);
}