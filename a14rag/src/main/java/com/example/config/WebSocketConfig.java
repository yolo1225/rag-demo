package com.example.config;


import com.corundumstudio.socketio.SocketIOServer;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
@Configuration
@Slf4j
public class WebSocketConfig {
    @Value("${socketio.port:9092}")
    private int socketIoPort;

    @Value("${socketio.host:0.0.0.0}")
    private String socketIoHost;
    private SocketIOServer socketIOServer;

    @Bean
    public SocketIOServer socketIOServer() {
        com.corundumstudio.socketio.Configuration config =
                new com.corundumstudio.socketio.Configuration();
        config.setHostname(socketIoHost);
        config.setPort(socketIoPort);

        // 允许跨域
        config.setOrigin("*");
        // 配置传输方式，同时支持WebSocket和polling
        config.setTransports(
                com.corundumstudio.socketio.Transport.WEBSOCKET,
                com.corundumstudio.socketio.Transport.POLLING
        );

        // 配置心跳参数
        config.setPingInterval(25000);
        config.setPingTimeout(60000);
        // 启动服务器
        socketIOServer = new SocketIOServer(config);
        socketIOServer.start();
        log.info("Socket.IO服务器已启动，主机: {}, 端口: {}", socketIoHost, socketIoPort);
        return socketIOServer;
    }

    @PreDestroy
    public void stopSocketIOServer() {
        if (socketIOServer != null) {
            socketIOServer.stop();
            log.info("Socket.IO服务器已停止");
        }
    }
}