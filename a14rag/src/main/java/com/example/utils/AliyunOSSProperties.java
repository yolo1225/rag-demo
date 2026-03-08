package com.example.utils;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

//管理OSS配置
@Data
@Component //交给IOC容器成为bean对象
@ConfigurationProperties(prefix = "aliyun.oss")
public class AliyunOSSProperties {
    public String endpoint;
    public String bucketName;
    public String region;
}
