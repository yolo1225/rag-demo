package com.hengshi.demo.model;

public class User {
    public int id;
    public String name;
    public String pwd;
    public String role;

    public User(int id, String name, String pwd, String role) {
        this.id = id;
        this.name = name;
        this.pwd = pwd;
        this.role = role;
    }
}