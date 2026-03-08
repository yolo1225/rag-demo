package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;

@SpringBootApplication
@ServletComponentScan
public class A14ragApplication {

    public static void main(String[] args) {
        // 全局禁用系统字体加载，强制使用 PDFBox 内置字体映射
        System.setProperty("pdfbox.fonts.use-system-fonts", "false");
        // 彻底禁用PDFBox系统字体扫描，防止损坏字体文件导致的初始化失败
        System.setProperty("pdfbox.fontcache", "");
        System.setProperty("org.apache.pdfbox.useNonStandardFonts", "false");
        System.setProperty("org.apache.pdfbox.loadSystemFonts", "false");

        // 忽略所有字体相关错误
        System.setProperty("org.apache.pdfbox.ignoreMissingFont", "true");
        System.setProperty("pdfbox.ignoreFontLoadErrors", "true");
        System.setProperty("org.apache.pdfbox.font.substitution", "true");

        // 禁用缓存和不必要的功能
        System.setProperty("pdfbox.useDiskCache", "false");
        System.setProperty("org.apache.pdfbox.metadata", "false");
        System.setProperty("org.apache.pdfbox.contentstream", "false");

        SpringApplication.run(A14ragApplication.class, args);
    }

}
