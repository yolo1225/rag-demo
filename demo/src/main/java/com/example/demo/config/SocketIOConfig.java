package com.example.demo.config;

import com.corundumstudio.socketio.SocketIOServer;
import com.corundumstudio.socketio.annotation.SpringAnnotationScanner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SocketIOConfig {

    @Value("${socketio.port:9092}")
    private int socketIoPort;

    @Value("${socketio.host:0.0.0.0}")
    private String socketIoHost;

    @Bean
    public SocketIOServer socketIOServer() {
        com.corundumstudio.socketio.Configuration config = 
            new com.corundumstudio.socketio.Configuration();
        config.setHostname(socketIoHost);
        config.setPort(socketIoPort);
        
        // 配置跨域
        config.setOrigin("*");
        
        // 配置传输方式
        config.setTransports(com.corundumstudio.socketio.Transport.WEBSOCKET);
        
        // 配置心跳参数
        config.setPingInterval(25000);
        config.setPingTimeout(60000);
        
        return new SocketIOServer(config);
    }

    @Bean
    public SpringAnnotationScanner springAnnotationScanner(SocketIOServer socketIOServer) {
        return new SpringAnnotationScanner(socketIOServer);
    }
}