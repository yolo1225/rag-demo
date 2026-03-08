package com.example.controller;

import com.example.entity.*;
import com.example.processor.MetadataExtractor;
import com.example.service.FileProcessingService;
import com.example.service.FileService;
import com.example.service.UserService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/kb")
public class FileController {
    @Autowired
    private FileService fileService;
    @Autowired
    private UserService userService;
    @Autowired
    private FileProcessingService fileProcessingService;
    @Autowired
    private MetadataExtractor metadataExtractor;
    @GetMapping("/{kbId}/files")
    public Result listAllFiles(@RequestHeader(value = "Authorization", required = false) String authorization,
                               @PathVariable String kbId,  FileQueryParam fileQueryParam){

        try {
            log.info("加载知识库的文件列表");
            User currentUser = userService.requireCurrentUser(authorization);
            List<Map<String, Object>> fileList = fileService.getFilesByKbId(currentUser, kbId,fileQueryParam);
            log.info("查询成功，返回 {} 个文件", fileList.size());
            return Result.success(fileList);
        } catch (Exception e) {
            log.error("查询文件列表失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }



    }

    /**
     * 获取文件详情
     */
    @GetMapping("/files/{fileId}")
    public Result getFileDetail(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @PathVariable("fileId") String fileId) {
        try {
            log.info("接收到文件详情查询请求，文件ID: {}", fileId);
            User currentUser = userService.requireCurrentUser(authorization);
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }
            log.info("查询文件详情成功");
            return Result.success(file);
        } catch (Exception e) {
            log.error("查询文件详情失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 重命名文件
     */
    @PutMapping("/files/{fileId}/rename")
    public Result renameFile(@RequestHeader(value = "Authorization", required = false) String authorization,
                             @PathVariable("fileId") String fileId,
                             @RequestBody Map<String, String> request) {
        try {
            log.info("接收到文件重命名请求，文件ID: {}", fileId);
            String newFileName = request.get("newName");
            if (newFileName == null || newFileName.trim().isEmpty()) {
                return Result.error("新文件名不能为空");
            }

            User currentUser = userService.requireCurrentUser(authorization);
            fileService.renameFile(currentUser, fileId, newFileName.trim());
            log.info("文件重命名成功");
            return Result.success();
        } catch (Exception e) {
            log.error("重命名文件失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }
    /**
     * 删除文件
     */
    @DeleteMapping("/files/{fileId}")
    public Result deleteFile(@RequestHeader(value = "Authorization", required = false) String authorization,
                             @PathVariable("fileId") String fileId) {
        try {
            log.info("接收到文件删除请求，文件ID: {}", fileId);
            User currentUser = userService.requireCurrentUser(authorization);
            fileService.deleteFile(currentUser, fileId);
            log.info("文件删除成功");
            return Result.success();
        } catch (Exception e) {
            log.error("删除文件失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 上传文件
     */
    @PostMapping("/{kbId}/files")
    public Result uploadFile(@RequestHeader(value = "Authorization", required = false) String authorization,
                             @PathVariable("kbId") String kbId,
                             @RequestParam("file") MultipartFile file,
                             @RequestParam("chunkingMethod") String chunkingMethod,
                             @RequestParam(value = "tempFileId", required = false) String tempFileId) {
        try {
            log.info("接收到文件上传请求，知识库ID: {}, 文件名: {}, 分块策略: {}",
                    kbId, file.getOriginalFilename(), chunkingMethod);

            User currentUser = userService.requireCurrentUser(authorization);

            File knowledgeBaseFile = fileService.createFile(currentUser,file,kbId,chunkingMethod);
            log.info("文件上传成功，已启动处理服务");
            return Result.success(knowledgeBaseFile);
        } catch (Exception e) {
            log.error("文件上传失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 预览文本文件内容
     */
    @GetMapping("/preview/text/{kbId}/{fileId}")
    public void previewTextFile(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @PathVariable("kbId") String kbId,
                                @PathVariable("fileId") String fileId,
                                HttpServletResponse response) {
        try {
            log.info("接收到文本文件预览请求，知识库ID: {}, 文件ID: {}", kbId, fileId);
            User currentUser = userService.requireCurrentUser(authorization);

            // 获取文件内容
            String content = fileService.getFileContent(currentUser, fileId);

            // 设置响应头 - 确保使用UTF-8编码
            response.setContentType("text/plain; charset=utf-8");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Content-Disposition", "inline");

            // 写入响应 - 使用字符流并指定编码
            java.io.PrintWriter writer = response.getWriter();
            writer.write(content);
            writer.flush();
            writer.close();

            log.info("文本文件预览成功");
        } catch (Exception e) {
            log.error("文本文件预览失败: {}", e.getMessage(), e);
            try {
                response.setStatus(500);
                response.setContentType("text/plain; charset=utf-8");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("文件预览失败: " + e.getMessage());
            } catch (Exception ex) {
                log.error("写入错误响应失败: {}", ex.getMessage());
            }
        }
    }

    /**
     * 预览文件（PDF、图片等）
     */
    @GetMapping("/preview/{kbId}/{fileId}")
    public void previewFile(@RequestHeader(value = "Authorization", required = false) String authorization,
                            @PathVariable("kbId") String kbId,
                            @PathVariable("fileId") String fileId,
                            HttpServletResponse response) {
        try {
            log.info("接收到文件预览请求，知识库ID: {}, 文件ID: {}", kbId, fileId);
            User currentUser = userService.requireCurrentUser(authorization);

            // 获取文件信息
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                response.setStatus(404);
                response.setContentType("text/plain; charset=utf-8");
                response.getWriter().write("文件不存在");
                return;
            }

            // 设置响应头
            String contentType = getContentType(file.getFileName());
            response.setContentType(contentType);
            response.setCharacterEncoding("UTF-8");

            // 处理文件名编码问题
            String fileName = file.getFileName();
            String encodedFileName = java.net.URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
            response.setHeader("Content-Disposition", "inline; filename=\"" + encodedFileName + "\"");

            // 流式处理：直接将文件流写入响应流
            ServletOutputStream outputStream = response.getOutputStream();
            fileService.getFileStream(currentUser, fileId, outputStream);
            outputStream.flush();
            outputStream.close();

            log.info("文件预览成功");
        } catch (Exception e) {
            log.error("文件预览失败: {}", e.getMessage(), e);
            try {
                response.setStatus(500);
                response.setContentType("text/plain; charset=utf-8");
                response.getWriter().write("文件预览失败: " + e.getMessage());
            } catch (Exception ex) {
                log.error("写入错误响应失败: {}", ex.getMessage());
            }
        }
    }


    /**
     * 根据文件名获取内容类型
     */
    private String getContentType(String fileName) {
        if (fileName == null) {
            return "application/octet-stream";
        }

        String lowerFileName = fileName.toLowerCase();
        if (lowerFileName.endsWith(".pdf")) {
            return "application/pdf";
        } else if (lowerFileName.endsWith(".png")) {
            return "image/png";
        } else if (lowerFileName.endsWith(".jpg") || lowerFileName.endsWith(".jpeg")) {
            return "image/jpeg";
        } else if (lowerFileName.endsWith(".gif")) {
            return "image/gif";
        } else if (lowerFileName.endsWith(".txt")) {
            return "text/plain; charset=utf-8";
        } else {
            return "application/octet-stream";
        }
    }

    /**
     * 获取文件分段列表
     */
    @GetMapping("/{kbId}/files/{fileId}/segments")
    public Result getFileSegments(@RequestHeader(value = "Authorization", required = false) String authorization,
                                  @PathVariable String kbId,
                                  @PathVariable String fileId,
                                  @RequestParam(value = "page", defaultValue = "0") int page,
                                  @RequestParam(value = "size", defaultValue = "20") int size,
                                  @RequestParam(value = "search", required = false) String search,
                                  @RequestParam(value = "chunkType", required = false) String chunkType) {
        try {
            log.info("获取文件分段列表，知识库ID: {}, 文件ID: {}, 页码: {}, 每页大小: {}, 搜索: {}, 分块类型: {}",
                    kbId, fileId, page, size, search, chunkType);

            User currentUser = userService.requireCurrentUser(authorization);
            // 获取文件信息
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }
            // 调用服务层获取分段列表
            Map<String, Object> result = fileService.getFileSegments(currentUser, fileId, page, size, search, chunkType);
            // 添加文件信息到响应
            result.put("file", file);
            log.info("获取文件分段列表成功，总数量: {}", result.get("total"));
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取文件分段列表失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 删除文件分段
     */
    @DeleteMapping("/{kbId}/files/{fileId}/segments/{segmentId}")
    public Result deleteFileSegment(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @PathVariable("kbId") String kbId,
                                    @PathVariable("fileId") String fileId,
                                    @PathVariable("segmentId") String segmentId) {
        try {
            log.info("接收到删除文件分段请求，文件ID: {}, 分段ID: {}", fileId, segmentId);
            User currentUser = userService.requireCurrentUser(authorization);

            // 验证文件存在
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }

            // 删除分段
            fileService.deleteFileSegment(currentUser, segmentId);

            log.info("删除文件分段成功");
            return Result.success();
        } catch (Exception e) {
            log.error("删除文件分段失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取指定父块的子块列表
     */
    @GetMapping("/{kbId}/files/{fileId}/segments/{parentId}/children")
    public Result getParentChildren(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @PathVariable String kbId,
                                    @PathVariable String fileId,
                                    @PathVariable String parentId,
                                    @RequestParam(value = "page", defaultValue = "0") int page,
                                    @RequestParam(value = "size", defaultValue = "20") int size) {
        try {
            log.info("获取父块的子块列表，知识库ID: {}, 文件ID: {}, 父块ID: {}, 页码: {}, 每页大小: {}",
                    kbId, fileId, parentId, page, size);

            User currentUser = userService.requireCurrentUser(authorization);
            // 获取文件信息
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }

            // 调用服务层获取子块列表
            Map<String, Object> result = fileService.getParentChildren(currentUser, fileId, parentId, page, size);

            log.info("获取父块的子块列表成功，总数量: {}", result.get("total"));
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取父块的子块列表失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取所有父块列表（包含子块数量统计）
     */
    @GetMapping("/{kbId}/files/{fileId}/parents")
    public Result getParentSegments(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @PathVariable String kbId,
                                    @PathVariable String fileId,
                                    @RequestParam(value = "page", defaultValue = "0") int page,
                                    @RequestParam(value = "size", defaultValue = "20") int size) {
        try {
            log.info("获取父块列表，知识库ID: {}, 文件ID: {}, 页码: {}, 每页大小: {}",
                    kbId, fileId, page, size);

            User currentUser = userService.requireCurrentUser(authorization);
            // 获取文件信息
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }

            // 调用服务层获取父块列表
            Map<String, Object> result = fileService.getParentSegments(currentUser, fileId, page, size);

            log.info("获取父块列表成功，总数量: {}", result.get("total"));
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取父块列表失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取文件处理状态和进度
     */
    @GetMapping("/files/{fileId}/status")
    public Result getFileStatus(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @PathVariable("fileId") String fileId) {
        try {
            log.info("获取文件状态，文件ID: {}", fileId);
            User currentUser = userService.requireCurrentUser(authorization);
            File file = fileService.getFileById(currentUser, fileId);
            if (file == null) {
                return Result.error("文件不存在");
            }

            Map<String, Object> statusInfo = new HashMap<>();
            statusInfo.put("fileId", file.getId());
            statusInfo.put("status", file.getStatus());
            statusInfo.put("message", "");
            // 获取实时进度
            int progress = fileProcessingService.getFileProgress(fileId);
            statusInfo.put("progress", progress);

            log.info("获取文件状态成功: {}, 进度: {}", file.getStatus(), progress);
            return Result.success(statusInfo);
        } catch (Exception e) {
            log.error("获取文件状态失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }
}
