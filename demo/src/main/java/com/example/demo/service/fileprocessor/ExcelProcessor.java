package com.example.demo.service.fileprocessor;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.service.EmbeddingService;
import com.example.demo.service.OcrService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;
import org.apache.poi.hssf.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import com.example.demo.util.ImageSizeUtil;
@Component
public class ExcelProcessor {

    private final EmbeddingService embeddingService;
    private final OcrService ocrService;
    private final DocumentVectorRepository documentVectorRepository;
    public ExcelProcessor(EmbeddingService embeddingService,
            OcrService ocrService,
            DocumentVectorRepository documentVectorRepository) {
        this.embeddingService = embeddingService;
        this.ocrService = ocrService;
        this.documentVectorRepository = documentVectorRepository;
    }


    /**
     * 处理Excel文件
     */
    public void processExcel(File file, MultipartFile multipartFile, int chunkSize, int overlap) {
        try {
            // 提取Excel文本
            List<String> content = extractExcelText(multipartFile);

            // 处理空内容
            if (content.isEmpty()) {
                saveEmptyDocumentVector(file, "无法提取内容的Excel文件");
                return;
            }

            //处理Excel中的图片
            processExcelImages(file, multipartFile, chunkSize, overlap);

            //处理Excel文本内容
            processExcelText(file, content);

        } catch (Exception e) {
            System.err.println("Excel文件处理失败: " + e.getMessage());
            e.printStackTrace();
            saveEmptyDocumentVector(file, "Excel处理异常: " + e.getMessage());
        }
    }

    private void processExcelText(File file, List<String> chunks) {
        int successfulChunks = 0;
        int failedChunks = 0;

        for (int i = 0; i < chunks.size(); i++) {
            String chunk = chunks.get(i);
            if (chunk.trim().isEmpty()) {
                continue;
            }

            try {
                float[] embedding = embeddingService.generateEmbedding(chunk);

                DocumentVector vector = new DocumentVector();
                vector.setContent(chunk);
                vector.setFile(file);
                vector.setKnowledgeBase(file.getKnowledgeBase());
                vector.setEmbedding(embedding);
                vector.setCreatedAt(LocalDateTime.now());

                Map<String, Object> metadataMap = new HashMap<>();
                metadataMap.put("doc_type", "excel");
                metadataMap.put("sheet_name", extractSheetName(chunk));
                metadataMap.put("table_type", detectTableType(chunk));
                metadataMap.put("source_file", file.getFileName());
                metadataMap.put("file_id", file.getId());
                vector.setMetadata(metadataMap);
                documentVectorRepository.save(vector);
                successfulChunks++;

            } catch (Exception e) {
                System.err.println("警告：无法为Excel文本块生成向量: " + e.getMessage());
                failedChunks++;
            }
        }

        System.out.println("Excel文件向量化完成: " + file.getFileName()
                + ", 成功块: " + successfulChunks
                + ", 失败块: " + failedChunks);
    }

    private void processExcelImages(File file, MultipartFile multipartFile, int chunkSize, int overlap) {
        try {
            List<byte[]> images = extractImagesFromExcel(multipartFile.getBytes());
            if (!images.isEmpty()) {
                System.out.println("从Excel中提取了 " + images.size() + " 张图像");

                for (int i = 0; i < images.size(); i++) {
                    byte[] imageData = images.get(i);
                    imageData = ImageSizeUtil.resizeImage(imageData);
                    String ocrText = ocrService.ocrImageToText(imageData);

                    if (ocrText != null && !ocrText.isBlank()) {
                        List<String> chunks = overlapChunks(ocrText, chunkSize, overlap);
                        for (String chunk : chunks) {
                            float[] embedding = embeddingService.generateEmbedding(chunk);

                            // 保存向量
                            DocumentVector vector = new DocumentVector();
                            vector.setContent(chunk);
                            vector.setFile(file);
                            vector.setKnowledgeBase(file.getKnowledgeBase());
                            vector.setEmbedding(embedding);
                            vector.setCreatedAt(LocalDateTime.now());

                            // 添加图片元数据，保持与文本块一致
                            Map<String, Object> metadata = new HashMap<>();
                            metadata.put("doc_type", "excel");
                            metadata.put("file_type", "excel_image");
                            metadata.put("image_index", i);
                            metadata.put("source_file", file.getFileName());
                            metadata.put("file_id", file.getId());
                            vector.setMetadata(metadata);

                            documentVectorRepository.save(vector);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("提取Excel图像时出错: " + e.getMessage());
        }
    }

    // extractExcelText方法提取文字
    private List<String> extractExcelText(MultipartFile multipartFile) throws IOException {
        List<String> chunks = new ArrayList<>();

        try (InputStream is = multipartFile.getInputStream(); Workbook workbook = WorkbookFactory.create(is)) {

            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                String sheetName = sheet.getSheetName();

                //识别标题行
                Row headerRow = detectHeaderRow(sheet);
                if (headerRow == null) {
                    continue;
                }

                // 构建结构化表格
                ExcelTable table = buildExcelTable(sheet, sheetName, headerRow);

                //根据表格类型应用不同策略
                TableType tableType = detectTableType(table);
                switch (tableType) {
                    case RELATIONAL:
                        chunks.addAll(processRelationalTable(table));
                        break;
                    case ANALYTICAL:
                        chunks.add(processAnalyticalTable(table));
                        break;
                    case HYBRID:
                        chunks.addAll(processHybridTable(table));
                        break;
                    default:
                        chunks.add(table.toMarkdown());
                }
            }
            return chunks;
        }
    }

    //智能识别标题行
    private Row detectHeaderRow(Sheet sheet) {
        int bestScore = -1;
        Row bestRow = null;
        // 扫描前 20 行，尽量找到最像标题的行
        int maxScan = Math.min(20, sheet.getLastRowNum() + 1);
        for (int i = 0; i < maxScan; i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            int score = 0;
            for (Cell cell : row) {
                String val = getCellValue(cell);
                if (!val.isEmpty() && !val.matches("\\d+\\.?\\d*")) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestRow = row;
            }
        }
        if (bestRow != null) {
            return bestRow;
        }
        // 兜底：返回首个非空行；若仍无，返回第 0 行
        for (Row row : sheet) {
            if (!isEmptyRow(row)) {
                return row;
            }
        }
        return sheet.getRow(0);
    }

    //构建结构化表格
    private ExcelTable buildExcelTable(Sheet sheet, String sheetName, Row headerRow) {
        ExcelTable table = new ExcelTable(sheetName);
        table.setHeader(extractRowValues(headerRow));
        // 处理数据
        for (Row row : sheet) {
            if (row.getRowNum() == headerRow.getRowNum() || isEmptyRow(row)) {
                continue;
            }
            table.addRow(extractRowValues(row));
        }

        // 处理合并单元格
        processMergedCells(sheet, table);
        return table;
    }

    // 新增表格类型枚举
    public enum TableType {
        RELATIONAL, // 关系型表格（客户信息、订单等）
        ANALYTICAL, // 分析型表格（销售报表、财务数据）
        HYBRID         // 混合型表格（带注释的表格）
    }

    //表格类型检测
    private TableType detectTableType(ExcelTable table) {
        //数值列比例
        long numericCols = table.getHeader().stream()
                .filter(col -> isNumericColumn(table, col))
                .count();
        double numericRatio = (double) numericCols / Math.max(1, table.getHeader().size());

        //行间相似度
        double rowSimilarity = table.getRowCount() > 1 ? 0.5 : 0;

        //关键词检测
        boolean hasSummary = table.getHeader().stream()
                .anyMatch(h -> h.contains("总计") || h.contains("合计")
                || h.contains("Total") || h.contains("Sum"));

        // 决策树
        if (numericRatio > 0.6 && (hasSummary || rowSimilarity > 0.7)) {
            return TableType.ANALYTICAL;
        } else if (numericRatio < 0.3 && rowSimilarity < 0.3) {
            return TableType.RELATIONAL;
        }
        return TableType.HYBRID;
    }

    // 辅助方法：判断是否为数值列
    private boolean isNumericColumn(ExcelTable table, String column) {
        int numericCount = 0;
        int columnIndex = table.getHeader().indexOf(column);

        if (columnIndex == -1) {
            return false;
        }

        for (List<String> row : table.getRows()) {
            if (columnIndex < row.size()) {
                String value = row.get(columnIndex);
                if (value != null && value.matches("[-+]?[0-9]*\\.?[0-9]+([eE][-+]?[0-9]+)?")) {
                    numericCount++;
                }
            }
        }
        return numericCount > table.getRowCount() * 0.7;
    }

    private boolean isEmptyRow(Row row) {
        if (row == null) {
            return true;
        }

        for (Cell cell : row) {
            if (cell != null) {
                String val = getCellValue(cell);
                if (!val.isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    //获取单元格值
    private String getCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }

        try {
            switch (cell.getCellType()) {
                case STRING:
                    return cell.getStringCellValue().trim();
                case NUMERIC:
                    if (DateUtil.isCellDateFormatted(cell)) {
                        return cell.getDateCellValue().toString();
                    } else {
                        // 处理科学计数法
                        if (cell.getNumericCellValue() > 1000000) {
                            return String.format("%.0f", cell.getNumericCellValue());
                        }
                        return String.valueOf(cell.getNumericCellValue());
                    }
                case BOOLEAN:
                    return String.valueOf(cell.getBooleanCellValue());
                case FORMULA:
                    try {
                        return cell.getStringCellValue().trim();
                    } catch (Exception e) {
                        return String.valueOf(cell.getNumericCellValue());
                    }
                default:
                    return "";
            }
        } catch (Exception e) {
            return "";
        }
    }

    private List<byte[]> extractImagesFromExcel(byte[] fileBytes) throws IOException {
        List<byte[]> images = new ArrayList<>();

        // 尝试XSSF (xlsx)
        try (InputStream is = new ByteArrayInputStream(fileBytes); XSSFWorkbook workbook = new XSSFWorkbook(is)) {

            for (Sheet sheet : workbook) {
                if (sheet instanceof XSSFSheet) {
                    XSSFSheet xssfSheet = (XSSFSheet) sheet;
                    if (xssfSheet.getDrawingPatriarch() != null) {
                        List<XSSFShape> shapes = xssfSheet.getDrawingPatriarch().getShapes();
                        for (XSSFShape shape : shapes) {
                            if (shape instanceof XSSFPicture) {
                                XSSFPicture picture = (XSSFPicture) shape;
                                images.add(picture.getPictureData().getData());
                            }
                        }
                    }
                }
            }
            return images;
        } catch (Exception e) {
            // 尝试HSSF (xls)
            try (InputStream is = new ByteArrayInputStream(fileBytes); HSSFWorkbook workbook = new HSSFWorkbook(is)) {

                for (Sheet sheet : workbook) {
                    if (sheet instanceof HSSFSheet) {
                        HSSFSheet hssfSheet = (HSSFSheet) sheet;
                        if (hssfSheet.getDrawingPatriarch() != null) {
                            for (HSSFShape shape : hssfSheet.getDrawingPatriarch().getChildren()) {
                                if (shape instanceof HSSFPicture) {
                                    HSSFPicture picture = (HSSFPicture) shape;
                                    images.add(picture.getPictureData().getData());
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                System.err.println("无法提取Excel中的图片: " + ex.getMessage());
            }
        }

        return images;
    }

    private void saveEmptyDocumentVector(File file, String contentPrefix) {
        try {
            String content = contentPrefix + ": " + file.getFileName();
            float[] embedding = embeddingService.generateEmbedding("EMPTY:" + file.getFileName());

            DocumentVector vector = new DocumentVector();
            vector.setContent(content);
            vector.setFile(file);
            vector.setKnowledgeBase(file.getKnowledgeBase());
            vector.setEmbedding(embedding);
            vector.setCreatedAt(LocalDateTime.now());

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("doc_type", "excel");
            metadata.put("source_file", file.getFileName());
            metadata.put("file_id", file.getId());
            vector.setMetadata(metadata);

            documentVectorRepository.save(vector);
        } catch (Exception e) {
            System.err.println("保存空Excel占位向量失败: " + e.getMessage());
        }
    }

    private static List<String> overlapChunks(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        int step = chunkSize - overlap;
        if (step <= 0) {
            step = chunkSize; // 安全保护
        }
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());
            chunks.add(text.substring(start, end));
            start += step;
        }
        return chunks;
    }

    // 新增：从文本块提取工作表名
    private String extractSheetName(String chunk) {
        Pattern pattern = Pattern.compile("### 工作表: ([^\\n]+)");
        Matcher matcher = pattern.matcher(chunk);
        return matcher.find() ? matcher.group(1) : "未知工作表";
    }

    // 新增：简单表格类型检测
    private String detectTableType(String chunk) {
        // 检查是否包含数值指标关键词
        if (chunk.contains("销售额") || chunk.contains("总计")
                || chunk.contains("Total") || chunk.contains("Sum")) {
            return "analytical"; // 分析型表格
        }
        return "relational"; // 关系型表格
    }

    // 新增：提取行值
    private List<String> extractRowValues(Row row) {
        List<String> values = new ArrayList<>();
        for (Cell cell : row) {
            values.add(getCellValue(cell));
        }
        return values;
    }

    // 新增：处理合并单元格
    private void processMergedCells(Sheet sheet, ExcelTable table) {
        for (CellRangeAddress mergedRegion : sheet.getMergedRegions()) {
            int firstRow = mergedRegion.getFirstRow();
            int lastRow = mergedRegion.getLastRow();
            int firstCol = mergedRegion.getFirstColumn();
            int lastCol = mergedRegion.getLastColumn();

            // 获取合并区域的值
            String value = getCellValue(sheet, firstRow, firstCol);

            // 在表格结构中标记
            for (int row = firstRow; row <= lastRow; row++) {
                for (int col = firstCol; col <= lastCol; col++) {
                    if (row != firstRow || col != firstCol) {
                        // 标记为合并单元格
                        table.setCellMetadata(row, col,
                                Collections.singletonMap("isMerged", true));
                    }
                }
            }
        }
    }

    // 新增：获取单元格值（带行列坐标）
    private String getCellValue(Sheet sheet, int row, int col) {
        Row r = sheet.getRow(row);
        if (r == null) {
            return "";
        }
        Cell cell = r.getCell(col);
        return getCellValue(cell);
    }

    // 关系型表格处理（按行分块）
    private List<String> processRelationalTable(ExcelTable table) {
        return IntStream.range(0, table.getRowCount())
                .mapToObj(rowIndex -> {
                    Map<String, String> rowMap = table.getRowAsMap(rowIndex);
                    String rowText = table.getHeader().stream()
                            .map(col -> col + ": " + rowMap.getOrDefault(col, ""))
                            .collect(Collectors.joining(", "));
                    // 为每条记录添加工作表前缀，方便 extractSheetName 与元数据设置
                    return "### 工作表: " + table.getSheetName() + "\n" + rowText;
                })
                .collect(Collectors.toList());
    }

    // 分析型表格处理（整表+摘要）
    private String processAnalyticalTable(ExcelTable table) {
        // 1. 生成表格摘要（简化版）
        String summary = "包含" + table.getRowCount() + "行数据，" + table.getHeader().size() + "列";

        // 2. 提取关键指标（简化版）
        String keyMetrics = "数据范围: 第1行到第" + table.getRowCount() + "行";

        // 3. 返回单一块
        return "### 工作表: " + table.getSheetName() + "\n\n"
                + table.toMarkdown() + "\n\n"
                + "**摘要**: " + summary + "\n"
                + "**关键指标**: " + keyMetrics;
    }

    // 混合型表格处理（分离表格和注释）
    private List<String> processHybridTable(ExcelTable table) {
        List<String> chunks = new ArrayList<>();
        chunks.add(table.toMarkdown());

        // 添加表格元数据说明
        chunks.add("### 工作表: " + table.getSheetName()
                + "\n表格类型: 混合型"
                + "\n行数: " + table.getRowCount()
                + "\n列数: " + table.getHeader().size());

        return chunks;
    }

    // 新增内部类：ExcelTable
    private static class ExcelTable {

        private final String sheetName;
        private final List<String> header = new ArrayList<>();
        private final List<List<String>> rows = new ArrayList<>();
        private final Map<String, Map<String, Object>> cellMetadata = new HashMap<>();

        public ExcelTable(String sheetName) {
            this.sheetName = sheetName;
        }

        public String getSheetName() {
            return sheetName;
        }

        public void setHeader(List<String> header) {
            this.header.clear();
            this.header.addAll(header);
        }

        public List<String> getHeader() {
            return new ArrayList<>(header);
        }

        public void addRow(List<String> row) {
            // 确保行长度与标题匹配
            List<String> paddedRow = new ArrayList<>(row);
            while (paddedRow.size() < header.size()) {
                paddedRow.add("");
            }
            rows.add(paddedRow);
        }

        public List<List<String>> getRows() {
            return new ArrayList<>(rows);
        }

        public int getRowCount() {
            return rows.size();
        }

        public Map<String, String> getRowAsMap(int rowIndex) {
            Map<String, String> rowMap = new HashMap<>();
            if (rowIndex < 0 || rowIndex >= rows.size()) {
                return rowMap;
            }

            List<String> row = rows.get(rowIndex);
            for (int i = 0; i < header.size() && i < row.size(); i++) {
                rowMap.put(header.get(i), row.get(i));
            }
            return rowMap;
        }

        public void setCellMetadata(int row, int col, Map<String, Object> metadata) {
            String key = row + "," + col;
            cellMetadata.put(key, metadata);
        }

        public Map<String, Object> getCellMetadata(int row, int col) {
            String key = row + "," + col;
            return cellMetadata.getOrDefault(key, Collections.emptyMap());
        }

        public String toMarkdown() {
            StringBuilder md = new StringBuilder();

            // 表头
            if (!header.isEmpty()) {
                md.append("| ").append(String.join(" | ", header)).append(" |\n");
                md.append("|").append(header.stream().map(h -> "---").collect(Collectors.joining("|"))).append("|\n");
            }

            // 数据行
            for (int i = 0; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                StringBuilder rowMd = new StringBuilder("| ");

                for (int j = 0; j < header.size(); j++) {
                    String cell = j < row.size() ? row.get(j) : "";

                    // 处理合并单元格
                    Map<String, Object> metadata = getCellMetadata(i, j);
                    boolean isMerged = (boolean) metadata.getOrDefault("isMerged", false);

                    if (isMerged) {
                        rowMd.append("↑ ").append(cell).append(" | ");
                    } else {
                        rowMd.append(cell).append(" | ");
                    }
                }
                md.append(rowMd).append("\n");
            }
            return md.toString();
        }
    }
}
