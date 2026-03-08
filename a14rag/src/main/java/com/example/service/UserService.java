package com.example.service;

import com.example.entity.LoginInfo;
import com.example.entity.User;

public interface UserService {
    LoginInfo login(User user);
    User requireCurrentUser(String authorizationHeader);
    boolean isSuper(User user);
    boolean register(User user);
}