package com.example.demo.component;

import com.corundumstudio.socketio.SocketIOServer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SocketIOServerRunner implements ApplicationRunner {

    @Autowired
    private SocketIOServer socketIOServer;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        // 启动Socket.IO服务器
        socketIOServer.startAsync();
        System.out.println("Socket.IO服务器启动成功，端口: " + socketIOServer.getConfiguration().getPort());
    }
}