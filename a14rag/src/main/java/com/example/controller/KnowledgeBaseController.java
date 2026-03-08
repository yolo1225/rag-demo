package com.example.controller;

import com.example.entity.KbQueryParam;
import com.example.entity.KnowledgeBase;
import com.example.entity.Result;
import com.example.entity.User;
import com.example.service.KnowledgeBaseService;
import com.example.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/kb")
//@CrossOrigin(origins = "http://localhost:5173")
public class KnowledgeBaseController {
    @Autowired
    private KnowledgeBaseService knowledgeBaseService;
    @Autowired
    private UserService userService;
    @GetMapping
    public Result getAllKnowledge(@RequestHeader(value = "Authorization", required = false) String authorization,
                                  KbQueryParam kbQueryParam){
        try {
            log.info("接收到知识库列表查询请求，Authorization头: {}", authorization != null ? "存在" : "缺失");
            User currentUser = userService.requireCurrentUser(authorization);
            log.info("查询用户{}的知识库列表", currentUser.getUsername());
            List<Map<String, Object>> knowledgeBases = knowledgeBaseService.getKnowledgeBaseListForUser(currentUser,kbQueryParam);
            log.info("查询成功，返回{}个知识库", knowledgeBases.size());
            return Result.success(knowledgeBases);
        } catch (Exception e) {
            log.error("查询知识库列表失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }
    @PostMapping
    public Result createKnowledge(@RequestHeader(value = "Authorization", required = false) String authorization,
                                  @RequestBody KnowledgeBase knowledgeBase){
        try {
            log.info("创建知识库：{}",knowledgeBase);
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.createKnowledge(currentUser,knowledgeBase);
            return Result.success();
        } catch (Exception e) {
            log.info("创建知识库失败：{}",e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public Result deleteKnowledge(@RequestHeader(value = "Authorization", required = false) String authorization,
                                  @PathVariable String id){
        try {
            log.info("删除知识库，ID为，{}",id);
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.deleteKnowledge(currentUser,id);
            log.info("知识库删除成功");
            return Result.success();
        } catch (Exception e) {
            log.info("删除知识库失败：{}",e.getMessage());
            return Result.error(e.getMessage());
        }
    }
    @PutMapping("/{id}")
    public Result updateKnowledge(@RequestHeader(value = "Authorization", required = false) String authorization,
                                  @PathVariable String id,@RequestBody KnowledgeBase knowledgeBase){
        try {
            log.info("更新知识库：{}", knowledgeBase.getName());
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.updateKnowledge(currentUser, knowledgeBase);
            return Result.success();
        } catch (Exception e) {
            log.info("更新知识库失败：{}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }
}
