package com.example.mapper;

import com.example.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {
    @Select("select * from users where username = #{username} and password = #{password}")
    User login(User user);

    @Select("Select * from users where id = #{id}")
    User findById(Long id);

    @Select("Select * from users where username = #{username}")
    User findByUsername(String username);

    @Insert("insert into users(username, password, name, email, role, created_at, updated_at) " +
            "values(#{username}, #{password}, #{name}, #{email}, #{role}, #{createdAt}, #{updatedAt})")
    int insert(User user);
}
