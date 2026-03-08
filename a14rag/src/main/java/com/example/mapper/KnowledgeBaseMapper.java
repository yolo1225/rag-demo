package com.example.mapper;


import com.example.entity.KbQueryParam;
import com.example.entity.KnowledgeBase;
import com.example.entity.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeBaseMapper {
    List<KnowledgeBase> getKnowledgeBaseListForUser(@Param("user") User user,
                                                    @Param("kbQueryParam") KbQueryParam kbQueryParam);

    void create(KnowledgeBase knowledgeBase);
    @Delete("delete from knowledge_bases where id = #{id}")
    void delete(String id);

    void update(KnowledgeBase knowledgeBase);

    @Select("select * from knowledge_bases where id = #{id}")
    KnowledgeBase getKnowledgeBaseById(String id);
}
