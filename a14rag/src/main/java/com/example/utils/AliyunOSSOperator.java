package com.example.utils;

import com.aliyun.oss.*;
import com.aliyun.oss.common.auth.CredentialsProviderFactory;
import com.aliyun.oss.common.auth.EnvironmentVariableCredentialsProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.GetObjectRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
@Slf4j
@Component
public class AliyunOSSOperator {

    //    private String endpoint = "https://oss-cn-beijing.aliyuncs.com";
//    private String bucketName = "java-tlias12";
//    private String region = "cn-beijing";
//方式一: 通过@Value注解一个属性一个属性的注入
//    @Value("${aliyun.oss.endpoint}")
//    private String endpoint;
//
//    @Value("${aliyun.oss.bucketName}")
//    private String bucketName;
//
//    @Value("${aliyun.oss.region}")
//    private String region;
    //方式二：通过实体类来管理属性
    @Autowired
    private AliyunOSSProperties aliyunOSSProperties;
    public String upload(byte[] content, String originalFilename) throws Exception {
        String endpoint = aliyunOSSProperties.getEndpoint();
        String bucketName = aliyunOSSProperties.getBucketName();
        String region = aliyunOSSProperties.getRegion();
        log.info("=== OSS 参数：endpoint={}", endpoint);

        // 从环境变量中获取访问凭证。请确保已设置环境变量OSS_ACCESS_KEY_ID和OSS_ACCESS_KEY_SECRET。
        EnvironmentVariableCredentialsProvider credentialsProvider = CredentialsProviderFactory.newEnvironmentVariableCredentialsProvider();

        // 填写Object完整路径，例如202406/1.png。Object完整路径中不能包含Bucket名称。
        //获取当前系统日期的字符串,格式为 yyyy/MM
        String dir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        //生成一个新的不重复的文件名
        String newFileName = UUID.randomUUID() + originalFilename.substring(originalFilename.lastIndexOf("."));
        String objectName = dir + "/" + newFileName;

        // 创建OSSClient实例。
        ClientBuilderConfiguration clientBuilderConfiguration = new ClientBuilderConfiguration();
        clientBuilderConfiguration.setSignatureVersion(SignVersion.V4);
        OSS ossClient = OSSClientBuilder.create()
                .endpoint(endpoint)
                .credentialsProvider(credentialsProvider)
                .clientConfiguration(clientBuilderConfiguration)
                .region(region)
                .build();

        try {
            ossClient.putObject(bucketName, objectName, new ByteArrayInputStream(content));
        } finally {
            ossClient.shutdown();
        }

        return endpoint.split("//")[0] + "//" + bucketName + "." + endpoint.split("//")[1] + "/" + objectName;
    }

    public byte[] download(String filePath) throws Exception {
        String endpoint = aliyunOSSProperties.getEndpoint();
        String bucketName = aliyunOSSProperties.getBucketName();
        String region = aliyunOSSProperties.getRegion();
        log.info("=== OSS 下载参数：endpoint={}, filePath={}", endpoint, filePath);

        // 从环境变量中获取访问凭证
        EnvironmentVariableCredentialsProvider credentialsProvider =
                CredentialsProviderFactory.newEnvironmentVariableCredentialsProvider();

        // 解析filePath获取objectName
        String objectName = filePath;
        if (objectName.startsWith("http")) {
            String host = bucketName + "." + endpoint.split("//")[1];
            int hostIndex = objectName.indexOf(host);
            if (hostIndex != -1) {
                objectName = objectName.substring(hostIndex + host.length() + 1);
            }
        }

        // 创建OSSClient实例
        ClientBuilderConfiguration clientBuilderConfiguration = new ClientBuilderConfiguration();
        clientBuilderConfiguration.setSignatureVersion(SignVersion.V4);

        OSS ossClient = OSSClientBuilder.create()
                .endpoint(endpoint)
                .credentialsProvider(credentialsProvider)
                .clientConfiguration(clientBuilderConfiguration)
                .region(region)
                .build();

        try {
            // ✅ SDK 3.x 正确方式：直接获取输入流
            GetObjectRequest getObjectRequest = new GetObjectRequest(bucketName, objectName);
            try (java.io.InputStream inputStream = ossClient.getObject(getObjectRequest).getObjectContent()) {
                return org.apache.commons.io.IOUtils.toByteArray(inputStream);
            }
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 流式下载文件
     */
    public void downloadToStream(String ossUrl, OutputStream outputStream) throws Exception {
        String endpoint = aliyunOSSProperties.getEndpoint();
        String bucketName = aliyunOSSProperties.getBucketName();
        String region = aliyunOSSProperties.getRegion();
        log.info("=== OSS 流式下载参数：endpoint={}, ossUrl={}", endpoint, ossUrl);

        // 从环境变量中获取访问凭证
        EnvironmentVariableCredentialsProvider credentialsProvider = CredentialsProviderFactory.newEnvironmentVariableCredentialsProvider();

        // 从OSS URL中提取objectName
        String objectName = extractObjectNameFromUrl(ossUrl, bucketName, endpoint);
        log.info("=== 提取的objectName: {}", objectName);

        // 创建OSSClient实例
        ClientBuilderConfiguration clientBuilderConfiguration = new ClientBuilderConfiguration();
        clientBuilderConfiguration.setSignatureVersion(SignVersion.V4);
        OSS ossClient = OSSClientBuilder.create()
                .endpoint(endpoint)
                .credentialsProvider(credentialsProvider)
                .clientConfiguration(clientBuilderConfiguration)
                .region(region)
                .build();

        try {
            // 流式下载
            // 流式下载并写入输出流
            GetObjectRequest getObjectRequest = new GetObjectRequest(bucketName, objectName);
            try (InputStream inputStream = ossClient.getObject(getObjectRequest).getObjectContent()) {
                // 缓冲读取，避免内存溢出
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
        } catch (Exception e) {
            log.error("OSS流式下载文件失败: {}", e.getMessage(), e);
            throw e;
        } finally {
            ossClient.shutdown();
        }
    }

    private String extractObjectNameFromUrl(String ossUrl, String bucketName, String endpoint) {
        try {
            // 解析URL
            java.net.URL url = new java.net.URL(ossUrl);
            String host = url.getHost();
            String path = url.getPath();

            // 去掉路径开头的斜杠
            if (path.startsWith("/")) {
                path = path.substring(1);
            }

            // 去掉可能的查询参数
            int queryIndex = path.indexOf("?");
            if (queryIndex != -1) {
                path = path.substring(0, queryIndex);
            }

            // 检查主机名是否包含bucketName和endpoint
            // 情况1: https://bucketName.endpoint/objectName
            String expectedHost = bucketName + "." + endpoint;
            if (host.equals(expectedHost)) {
                return path;
            }

            // 情况2: https://endpoint/bucketName/objectName
            if (path.startsWith(bucketName + "/")) {
                return path.substring(bucketName.length() + 1);
            }

            // 情况3: 其他格式，直接返回路径（可能需要根据实际情况调整）
            return path;
        } catch (Exception e) {
            log.error("解析OSS URL失败: {}", e.getMessage(), e);
            // 如果解析失败，尝试直接使用路径部分
            int lastSlashIndex = ossUrl.lastIndexOf("/");
            if (lastSlashIndex != -1) {
                return ossUrl.substring(lastSlashIndex + 1);
            }
            return ossUrl;
        }
    }
}

