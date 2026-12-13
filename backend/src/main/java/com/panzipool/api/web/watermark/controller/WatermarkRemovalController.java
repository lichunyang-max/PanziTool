package com.panzipool.api.web.watermark.controller;

import com.panzipool.api.web.watermark.service.WatermarkRemovalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * 图片去水印控制器（基于 OpenCV 图像修复）。
 *
 * <p>接口：</p>
 * <ul>
 *   <li>{@code POST /watermark/inpaint}：按用户涂抹蒙版修复（image + mask + radius + method）</li>
 *   <li>{@code POST /watermark/auto-inpaint}：自动识别角标水印并修复（image + radius + method）</li>
 * </ul>
 *
 * <p>响应均为修复后的 PNG 图片字节流（{@code image/png}）。</p>
 */
@Tag(name = "Watermark Removal", description = "图片去水印（OpenCV 图像修复）")
@RestController
@RequestMapping("/watermark")
public class WatermarkRemovalController {

    private final WatermarkRemovalService service;

    public WatermarkRemovalController(WatermarkRemovalService service) {
        this.service = service;
    }

    @Operation(summary = "按蒙版去水印", description = "上传原图与用户涂抹的蒙版 PNG，使用 OpenCV inpaint 修复蒙版区域")
    @PostMapping(value = "/inpaint", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> inpaint(
            @Parameter(description = "原图", required = true) @RequestParam("image") MultipartFile image,
            @Parameter(description = "蒙版图片（白色为需修复区域）", required = true) @RequestParam("mask") MultipartFile mask,
            @Parameter(description = "修复采样半径 1~25") @RequestParam(value = "radius", defaultValue = "6") int radius,
            @Parameter(description = "修复算法：telea / ns") @RequestParam(value = "method", defaultValue = "telea") String method)
            throws IOException {
        byte[] png = service.inpaint(service.readBytes(image), service.readBytes(mask), radius, method);
        return pngResponse(png);
    }

    @Operation(summary = "一键去水印", description = "自动识别图片左下/右下角的白色平台角标水印并修复，无需涂抹蒙版")
    @PostMapping(value = "/auto-inpaint", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> autoInpaint(
            @Parameter(description = "原图", required = true) @RequestParam("image") MultipartFile image,
            @Parameter(description = "修复采样半径 1~25") @RequestParam(value = "radius", defaultValue = "5") int radius,
            @Parameter(description = "修复算法：telea / ns") @RequestParam(value = "method", defaultValue = "telea") String method)
            throws IOException {
        byte[] png = service.autoInpaint(service.readBytes(image), radius, method);
        return pngResponse(png);
    }

    private ResponseEntity<byte[]> pngResponse(byte[] png) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setCacheControl(CacheControl.maxAge(0, TimeUnit.SECONDS).cachePrivate().mustRevalidate());
        headers.setContentLength(png.length);
        return new ResponseEntity<>(png, headers, org.springframework.http.HttpStatus.OK);
    }
}
