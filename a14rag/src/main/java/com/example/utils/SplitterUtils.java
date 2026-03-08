package com.example.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public class SplitterUtils {
    /* ====== 默认分隔符，按语义优先级降序 ====== */
    private static final List<String> DEFAULT_SEPARATORS = Arrays.asList("\n\n", "\n", "。", "！", "？", "；", "，", "：");

    /* ====== 预编译正则，提升性能 ====== */
    private static final List<Pattern> SEP_PATTERNS = new ArrayList<>();
    static {
        for (String s : DEFAULT_SEPARATORS) {
            SEP_PATTERNS.add(Pattern.compile(Pattern.quote(s)));
        }
    }

    /* ====== 不可实例化 ====== */
    private SplitterUtils() {}

    /**
     * 快捷方法：使用默认分隔符、默认 512 长度、0 重叠
     */
    public static List<String> split(String text) {
        return split(text, 512, 0);
    }

    /**
     * 递归分块主入口
     *
     * @param text      原始文本
     * @param maxSize   每块最大字符数（英文=1字符）
     * @param overlap   相邻块重叠字符数（可缓解上下文截断）
     * @param trim      是否去掉每块首尾空白
     * @param normalize 是否把连续空白（含换行）压缩成单个空格
     */
    public static List<String> split(String text,
                                     int maxSize,
                                     int overlap,
                                     boolean trim,
                                     boolean normalize) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must > 0");
        }
        if (overlap < 0 || overlap >= maxSize) {
            throw new IllegalArgumentException("0 <= overlap < maxSize");
        }

        if (normalize) {
            text = text.replaceAll("\\s+", " ");
        }

        List<String> chunks = new ArrayList<>();
        split0(text, maxSize, 0, chunks);
        // 处理重叠
        if (overlap > 0 && chunks.size() > 1) {
            chunks = applyOverlap(chunks, overlap);
        }
        // 处理 trim
        if (trim) {
            for (int i = 0; i < chunks.size(); i++) {
                chunks.set(i, chunks.get(i).trim());
            }
        }
        return chunks;
    }

    /* 简化重载 */
    public static List<String> split(String text, int maxSize, int overlap) {
        return split(text, maxSize, overlap, true, true);
    }

    /* ===================== 私有递归逻辑 ===================== */

    /**
     * 递归切分
     * @param str       剩余待切分字符串
     * @param max       最大块长
     * @param sepIndex  当前使用的分隔符在 SEP_PATTERNS 中的下标
     * @param out       结果收集器
     */
    private static void split0(String str, int max, int sepIndex, List<String> out) {
        // 如果已经满足长度，直接整块拿走
        if (str.length() <= max) {
            out.add(str);
            return;
        }
        // 所有分隔符都尝试完，仍太长，只能按字符硬切
        if (sepIndex >= SEP_PATTERNS.size()) {
            out.add(str.substring(0, max));
            split0(str.substring(max), max, sepIndex, out);
            return;
        }
        Pattern sepRegex = SEP_PATTERNS.get(sepIndex);
        // 从后往前找切分点，保证语义完整
        int cutPoint = -1;
        java.util.regex.Matcher m = sepRegex.matcher(str);
        while (m.find() && m.end() <= max) {
            cutPoint = m.end();
        }
        if (cutPoint > 0) {
            // 成功找到可切分点
            out.add(str.substring(0, cutPoint));
            split0(str.substring(cutPoint), max, 0, out);
        } else {
            // 当前分隔符无法切，就降级到更细粒度
            split0(str, max, sepIndex + 1, out);
        }
    }

    /* ===================== 重叠处理 ===================== */
    private static List<String> applyOverlap(List<String> chunks, int overlap) {
        List<String> res = new ArrayList<>(chunks.size());
        String prev = "";
        for (String chunk : chunks) {
            if (prev.length() > overlap) {
                String overlapPart = prev.substring(prev.length() - overlap);
                res.add(overlapPart + chunk);
            } else {
                res.add(chunk);
            }
            prev = chunk;
        }
        return res;
    }
}
