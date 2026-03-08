package com.example.controller;

import com.example.entity.Result;
import com.example.utils.AliyunOSSOperator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@Slf4j
@RestController
public class UploadController {
    //磁盘文件上传
//    private static final String UPLOAD_DIR = "D:/images/";
//    @PostMapping("/upload")
//    public Result upload(String username, Integer age, MultipartFile file) throws IOException {
//        log.info("上传文件：{}，{}，{}",username,age,file);
//        if(!file.isEmpty()){
    ////            file.transferTo(new File("D:\\images\\" + file.getOriginalFilename()));
//            //生成唯一文件名
//            String originalFileName = file.getOriginalFilename();
//            String extName = originalFileName.substring(originalFileName.lastIndexOf("."));
//            String uniqueFileName = UUID.randomUUID().toString().replace("-","") + extName;
//            //拼接完整的文件路径
//            File targetFile = new File(UPLOAD_DIR + uniqueFileName);
//            //如果目标目录不存在，则创建它
//            if(!targetFile.getParentFile().exists()){
//                targetFile.getParentFile().mkdirs();
//            }
//            //保存文件
//            file.transferTo(targetFile);
//        }
//        return Result.success();
//    }

    @Autowired
    private AliyunOSSOperator aliyunOSSOperator;

    @PostMapping("/upload")
    public Result upload(MultipartFile file) throws Exception {
        log.info("上传文件：{}",file);
        if(!file.isEmpty()){
            String originalFileName = file.getOriginalFilename();
            String extName = originalFileName.substring(originalFileName.lastIndexOf("."));
            String uniqueFileName = UUID.randomUUID().toString().replace("-","") + extName;
            String url = aliyunOSSOperator.upload(file.getBytes(), uniqueFileName);
            return Result.success(url);
        }
        return Result.error("上传失败");
    }
}
