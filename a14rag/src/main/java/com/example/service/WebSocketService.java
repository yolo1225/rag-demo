package com.example.service;

import com.corundumstudio.socketio.SocketIOServer;
import com.corundumstudio.socketio.SocketIOClient;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class WebSocketService {

    @Autowired
    private SocketIOServer socketIOServer;

    // 存储客户端连接，key: kbId, value: 客户端列表
    private final Map<String, Map<String, SocketIOClient>> clientMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // 注册事件处理器
        socketIOServer.addEventListener("join-room", String.class, (client, kbId, ackSender) -> {
            log.info("客户端加入房间: {}", kbId);
            joinRoom(client, kbId);
        });

        socketIOServer.addEventListener("leave-room", String.class, (client, kbId, ackSender) -> {
            log.info("客户端离开房间: {}", kbId);
            leaveRoom(client, kbId);
        });

        // 连接事件
        socketIOServer.addConnectListener(client -> {
            log.info("客户端连接: {}", client.getSessionId());
        });

        // 断开连接事件
        socketIOServer.addDisconnectListener(client -> {
            log.info("客户端断开连接: {}", client.getSessionId());
            // 清理所有房间中的该客户端
            for (String kbId : clientMap.keySet()) {
                Map<String, SocketIOClient> clients = clientMap.get(kbId);
                if (clients != null) {
                    clients.remove(client.getSessionId().toString());
                }
            }
        });
    }

    /**
     * 客户端加入房间
     */
    public void joinRoom(SocketIOClient client, String kbId) {
        Map<String, SocketIOClient> clients = clientMap.computeIfAbsent(kbId, k -> new ConcurrentHashMap<>());
        clients.put(client.getSessionId().toString(), client);
        log.info("客户端 {} 加入房间 {}, 当前房间人数: {}", client.getSessionId(), kbId, clients.size());
    }

    /**
     * 客户端离开房间
     */
    public void leaveRoom(SocketIOClient client, String kbId) {
        Map<String, SocketIOClient> clients = clientMap.get(kbId);
        if (clients != null) {
            clients.remove(client.getSessionId().toString());
            log.info("客户端 {} 离开房间 {}, 当前房间人数: {}", client.getSessionId(), kbId, clients.size());
        }
    }

    /**
     * 发送文件状态更新
     */
    public void sendFileStatusUpdate(String kbId, String fileId, String status, String message) {
        Map<String, Object> data = new ConcurrentHashMap<>();
        data.put("fileId", fileId);
        data.put("status", status);
        data.put("message", message);
        
        broadcastToRoom(kbId, "file-status-update", data);
    }

    /**
     * 发送文件处理进度
     */
    public void sendFileProcessingProgress(String kbId, String fileId, int progress, String message) {
        Map<String, Object> data = new ConcurrentHashMap<>();
        data.put("fileId", fileId);
        data.put("progress", progress);
        data.put("message", message);
        
        broadcastToRoom(kbId, "file-processing-progress", data);
    }

    /**
     * 向房间广播消息
     */
    private void broadcastToRoom(String kbId, String event, Object data) {
        Map<String, SocketIOClient> clients = clientMap.get(kbId);
        if (clients != null && !clients.isEmpty()) {
            for (SocketIOClient client : clients.values()) {
                if (client.isChannelOpen()) {
                    client.sendEvent(event, data);
                    log.info("向客户端 {} 发送事件 {}: {}", client.getSessionId(), event, data);
                }
            }
        }
    }

    @PreDestroy
    public void destroy() {
        clientMap.clear();
    }
}