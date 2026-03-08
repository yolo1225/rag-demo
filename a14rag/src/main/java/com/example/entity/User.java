package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class User {
    private Long id;

    private String username;
    private String password;
    private String name;
    private String image;
    private String email;
    private String role = "USER";
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

}
