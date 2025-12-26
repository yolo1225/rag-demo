package com.example.demo.handler;

import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIOServer;
import com.corundumstudio.socketio.annotation.OnConnect;
import com.corundumstudio.socketio.annotation.OnDisconnect;
import com.corundumstudio.socketio.annotation.OnEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SocketIOEventHandler {

    @Autowired
    private SocketIOServer socketIOServer;

    // 存储客户端连接信息，key为sessionId，value为知识库ID
    private final Map<String, String> clientKnowledgeBaseMap = new ConcurrentHashMap<>();

    @OnConnect
    public void onConnect(SocketIOClient client) {
        String kbId = client.getHandshakeData().getSingleUrlParam("kbId");
        if (kbId != null) {
            clientKnowledgeBaseMap.put(client.getSessionId().toString(), kbId);
            System.out.println("客户端连接成功 - SessionId: " + client.getSessionId() + ", 知识库ID: " + kbId);
        } else {
            System.out.println("客户端连接成功，但未提供知识库ID - SessionId: " + client.getSessionId());
        }
    }

    @OnDisconnect
    public void onDisconnect(SocketIOClient client) {
        String sessionId = client.getSessionId().toString();
        String kbId = clientKnowledgeBaseMap.remove(sessionId);
        System.out.println("客户端断开连接 - SessionId: " + sessionId + ", 知识库ID: " + kbId);
    }

    @OnEvent("join-room")
    public void onJoinRoom(SocketIOClient client, String kbId) {
        if (kbId != null) {
            client.joinRoom(kbId);
            clientKnowledgeBaseMap.put(client.getSessionId().toString(), kbId);
            System.out.println("客户端加入房间 - SessionId: " + client.getSessionId() + ", 知识库ID: " + kbId);
        }
    }

    @OnEvent("leave-room")
    public void onLeaveRoom(SocketIOClient client, String kbId) {
        if (kbId != null) {
            client.leaveRoom(kbId);
            clientKnowledgeBaseMap.remove(client.getSessionId().toString());
            System.out.println("客户端离开房间 - SessionId: " + client.getSessionId() + ", 知识库ID: " + kbId);
        }
    }

    // 向特定知识库的所有客户端发送文件状态更新
    public void sendFileStatusUpdate(String kbId, String fileId, String status, String message) {
        Map<String, Object> data = Map.of(
            "fileId", fileId,
            "status", status,
            "message", message
        );
        
        System.out.println("发送文件状态更新 - 知识库ID: " + kbId + ", 文件ID: " + fileId + ", 状态: " + status);
        socketIOServer.getRoomOperations(kbId).sendEvent("file-status-update", data);
    }

    // 向特定知识库的所有客户端发送文件处理进度
    public void sendFileProcessingProgress(String kbId, String fileId, int progress, String message) {
        Map<String, Object> data = Map.of(
            "fileId", fileId,
            "progress", progress,
            "message", message
        );
        
        System.out.println("发送文件处理进度 - 知识库ID: " + kbId + ", 文件ID: " + fileId + ", 进度: " + progress + "%");
        socketIOServer.getRoomOperations(kbId).sendEvent("file-processing-progress", data);
    }
}