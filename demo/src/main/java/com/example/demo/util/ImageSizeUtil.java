package com.example.demo.util;

import okhttp3.*;
import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;

import java.io.IOException;
import java.util.Base64;
public final class ImageSizeUtil {

    private static final OkHttpClient CLIENT = new OkHttpClient();
    private static final Gson GSON = new Gson();

    /** 20 MB 硬上限 */
    private static final int MAX_TINYPNG_BYTES = 20 * 1024 * 1024;
    private static final int MAX_SIZE = 10 * 1024 * 1024;
    private static final String TINYPNG_API_KEY = "tt7bxv9TwRZmvCYyflCxv7hxk0mF1Crd";
    /**
     * 压缩图片并返回 byte[]
     * @param apiKey 从 https://tinypng.com/developers 获取
     * @param image  原始图片二进制
     * @return       压缩后图片二进制
     * @throws IOException 超过 20 MB 或 API 异常
     */
    public static byte[] resizeImage(byte[] image) throws IOException {
        if (image.length > MAX_SIZE) {
            return compress(TINYPNG_API_KEY, image);
        }
        return image;
    }
    public static byte[] compress(String apiKey, byte[] image) throws IOException {
        if (image.length > MAX_TINYPNG_BYTES) {
            throw new IOException("图片 " + image.length + " bytes 超过 TinyPNG 20 MB 限制");
        }

        // 1. 上传原图
        RequestBody body = RequestBody.create(image,
                MediaType.parse("application/octet-stream")); // 通用二进制
        Request upload = new Request.Builder()
                .url("https://api.tinify.com/shrink")
                .addHeader("Authorization",
                        "Basic " + Base64.getEncoder().encodeToString(("api:" + apiKey).getBytes()))
                .post(body)
                .build();

        try (Response resp = CLIENT.newCall(upload).execute()) {
            if (!resp.isSuccessful()) {
                throw new IOException("TinyPNG 上传失败 " + resp.code() + " " + resp.body().string());
            }
            String json = resp.body().string();
            String downUrl = GSON.fromJson(json, Resp.class).output.url;

            // 2. 下载压缩图
            Request down = new Request.Builder().url(downUrl).build();
            try (Response d = CLIENT.newCall(down).execute()) {
                return d.body().bytes();
            }
        }
    }

    /* ---------- 内部 JSON 映射 ---------- */
    private static class Resp {
        @SerializedName("output")
        Output output;
        private static class Output {
            String url;
        }
    }

     private ImageSizeUtil() {}
}