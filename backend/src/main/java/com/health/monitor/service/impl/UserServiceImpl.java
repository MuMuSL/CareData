package com.health.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.health.monitor.dto.LoginDTO;
import com.health.monitor.dto.RegisterDTO;
import com.health.monitor.entity.User;
import com.health.monitor.mapper.UserMapper;
import com.health.monitor.service.UserService;
import com.health.monitor.utils.JwtUtils;
import com.health.monitor.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    @Override
    public LoginVO register(RegisterDTO dto) {
        // 检查用户名重复
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername())
        );
        if (count > 0) {
            throw new RuntimeException("用户名已存在");
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname() != null ? dto.getNickname() : dto.getUsername());
        user.setAge(dto.getAge());
        user.setGender(dto.getGender() != null ? dto.getGender() : 0);
        userMapper.insert(user);

        return buildLoginVO(user);
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername())
        );
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new RuntimeException("用户名或密码错误");
        }
        return buildLoginVO(user);
    }

    @Override
    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public User updateProfile(Long userId, User update) {
        update.setId(userId);
        update.setPassword(null); // 不允许此接口改密码
        userMapper.updateById(update);
        return userMapper.selectById(userId);
    }

    private LoginVO buildLoginVO(User user) {
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtils.generateToken(user.getId(), user.getUsername()));
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setUserId(user.getId());
        return vo;
    }
}