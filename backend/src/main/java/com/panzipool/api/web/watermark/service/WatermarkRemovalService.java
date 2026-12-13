package com.panzipool.api.web.watermark.service;

import com.panzipool.api.common.BusinessException;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.indexer.IntIndexer;
import org.bytedeco.opencv.global.opencv_core;
import org.bytedeco.opencv.global.opencv_imgcodecs;
import org.bytedeco.opencv.global.opencv_imgproc;
import org.bytedeco.opencv.global.opencv_photo;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.MatVector;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.Scalar;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.opencv.global.opencv_core.*;
import static org.bytedeco.opencv.global.opencv_imgcodecs.*;
import static org.bytedeco.opencv.global.opencv_imgproc.*;
import static org.bytedeco.opencv.global.opencv_photo.INPAINT_NS;
import static org.bytedeco.opencv.global.opencv_photo.INPAINT_TELEA;

/**
 * 图片去水印服务（基于 OpenCV / JavaCV）。
 *
 * <p>移植自参考实现（Python + cv2）：</p>
 * <ul>
 *   <li>{@link #inpaint(byte[], byte[], int, String)}：按用户涂抹的蒙版做图像修复（Telea / NS）</li>
 *   <li>{@link #autoInpaint(byte[], int, String)}：自动扫描全图多个位置的常见文字水印并修复</li>
 * </ul>
 *
 * <p>修复核心为 OpenCV 的 {@code cv::inpaint}，其效果明显优于纯前端 canvas 扩散算法。</p>
 */
@Service
public class WatermarkRemovalService {

    /** 单张图片最大字节数（25MB） */
    private static final long MAX_BYTES = 25L * 1024 * 1024;

    /**
     * 按蒙版修复图片。
     *
     * @param imageBytes 原图字节
     * @param maskBytes  蒙版图片字节（白色区域为需修复部分）
     * @param radius     修复采样半径（1~25）
     * @param method     修复算法：telea / ns
     * @return 修复后的 PNG 字节
     */
    public byte[] inpaint(byte[] imageBytes, byte[] maskBytes, int radius, String method) {
        validateImage(imageBytes);
        if (maskBytes == null || maskBytes.length == 0) {
            throw new BusinessException(400, "缺少蒙版数据", HttpStatus.BAD_REQUEST);
        }

        Mat bgr = decodeBgr(imageBytes);
        Mat alpha = extractAlpha(imageBytes);
        Mat mask = decodeMask(maskBytes, bgr.cols(), bgr.rows());

        Mat result = doInpaint(bgr, mask, radius, method);
        byte[] png = encodePng(result, alpha, mask);

        bgr.release();
        if (alpha != null) alpha.release();
        mask.release();
        result.release();
        return png;
    }

    /**
     * 自动扫描全图常见文字水印并修复，包括四角、中央及重复出现的水印。
     *
     * @param imageBytes 原图字节
     * @param radius     修复采样半径
     * @param method     修复算法
     * @return 修复后的 PNG 字节
     */
    public byte[] autoInpaint(byte[] imageBytes, int radius, String method) {
        validateImage(imageBytes);
        Mat bgr = decodeBgr(imageBytes);
        Mat alpha = extractAlpha(imageBytes);
        Mat mask = detectWatermarkMask(bgr);

        if (countNonZero(mask) == 0) {
            bgr.release();
            if (alpha != null) alpha.release();
            mask.release();
            throw new BusinessException(422, "未检测到可自动识别的水印，请切换到手动涂抹模式", HttpStatus.UNPROCESSABLE_ENTITY);
        }

        Mat result = doInpaint(bgr, mask, radius, method);
        byte[] png = encodePng(result, alpha, mask);

        bgr.release();
        if (alpha != null) alpha.release();
        mask.release();
        result.release();
        return png;
    }

    // ------------------------------------------------------------------
    // 内部工具方法
    // ------------------------------------------------------------------

    private void validateImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException(400, "缺少图片数据", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > MAX_BYTES) {
            throw new BusinessException(413, "图片超过 25MB 限制", HttpStatus.PAYLOAD_TOO_LARGE);
        }
    }

    /** 解码原图为 BGR 三通道 Mat。 */
    private Mat decodeBgr(byte[] bytes) {
        Mat raw = imdecode(new Mat(new BytePointer(bytes)), IMREAD_UNCHANGED);
        if (raw.empty()) {
            raw.release();
            throw new BusinessException(400, "无法解析上传的图片", HttpStatus.BAD_REQUEST);
        }
        Mat bgr;
        if (raw.channels() == 1) {
            bgr = new Mat();
            cvtColor(raw, bgr, COLOR_GRAY2BGR);
            raw.release();
        } else if (raw.channels() == 4) {
            bgr = new Mat();
            cvtColor(raw, bgr, COLOR_BGRA2BGR);
            // alpha 在 extractAlpha 里重新解码
            raw.release();
        } else {
            bgr = raw;
        }
        return bgr;
    }

    /** 从原图字节提取 alpha 通道（若无透明通道返回 null）。 */
    private Mat extractAlpha(byte[] bytes) {
        Mat raw = imdecode(new Mat(new BytePointer(bytes)), IMREAD_UNCHANGED);
        if (raw.channels() != 4) {
            raw.release();
            return null;
        }
        MatVector channels = new MatVector();
        split(raw, channels);
        Mat alpha = channels.get(3).clone();
        raw.release();
        for (int i = 0; i < 3; i++) {
            channels.get(i).release();
        }
        return alpha;
    }

    /** 解码蒙版为单通道二值 Mat（白色=需修复），尺寸对齐到原图。 */
    private Mat decodeMask(byte[] maskBytes, int targetW, int targetH) {
        Mat maskColor = imdecode(new Mat(new BytePointer(maskBytes)), IMREAD_GRAYSCALE);
        if (maskColor.empty()) {
            maskColor.release();
            throw new BusinessException(400, "无法解析蒙版图片", HttpStatus.BAD_REQUEST);
        }
        Mat resized = new Mat();
        if (maskColor.cols() != targetW || maskColor.rows() != targetH) {
            resize(maskColor, resized, new org.bytedeco.opencv.opencv_core.Size(targetW, targetH), 0, 0, INTER_NEAREST);
            maskColor.release();
        } else {
            resized = maskColor;
        }
        Mat binary = new Mat();
        threshold(resized, binary, 10, 255, THRESH_BINARY);
        resized.release();
        if (countNonZero(binary) == 0) {
            binary.release();
            throw new BusinessException(400, "蒙版为空，请先涂抹水印区域", HttpStatus.BAD_REQUEST);
        }
        return binary;
    }

    /** 执行 OpenCV 图像修复。 */
    private Mat doInpaint(Mat bgr, Mat mask, int radius, String method) {
        int r = Math.max(1, Math.min(radius, 25));
        int flag = "ns".equalsIgnoreCase(method) ? INPAINT_NS : INPAINT_TELEA;
        Mat result = new Mat();
        opencv_photo.inpaint(bgr, mask, result, r, flag);
        return result;
    }

    /** 编码结果为 PNG；若原图带 alpha，则修复区域 alpha 置为 255。 */
    private byte[] encodePng(Mat bgrResult, Mat alpha, Mat mask) {
        Mat toEncode;
        if (alpha != null) {
            // 修复区域的 alpha 强制为 255
            Mat fixedAlpha = new Mat();
            alpha.copyTo(fixedAlpha);
            Mat whiteValue = new Mat(1, 1, CV_8UC1, new Scalar(255));
            fixedAlpha.setTo(whiteValue, mask);
            whiteValue.release();
            MatVector bgrCh = new MatVector();
            split(bgrResult, bgrCh);
            MatVector out = new MatVector(bgrCh.get(0), bgrCh.get(1), bgrCh.get(2), fixedAlpha);
            toEncode = new Mat();
            merge(out, toEncode);
            for (int i = 0; i < 3; i++) bgrCh.get(i).release();
            fixedAlpha.release();
        } else {
            toEncode = bgrResult;
        }
        BytePointer buf = new BytePointer();
        boolean ok = imencode(".png", toEncode, buf);
        byte[] png = new byte[(int) buf.limit()];
        buf.get(png);
        buf.deallocate();
        if (toEncode != bgrResult) toEncode.release();
        if (!ok) {
            throw new BusinessException(500, "结果编码失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return png;
    }

    // ------------------------------------------------------------------
    // 水印自动检测
    // ------------------------------------------------------------------

    /**
     * 检测全图多个位置的常见文字水印，返回二值蒙版。
     *
     * <p>角标检测沿用白色文字模型；全图检测同时利用局部亮/暗对比，
     * 因而也能处理浅色背景上的灰色水印。先严格识别，没有结果时再放宽条件。</p>
     */
    private Mat detectWatermarkMask(Mat bgr) {
        Mat mask = detectWithTolerance(bgr, false);
        if (countNonZero(mask) == 0) {
            mask.release();
            mask = detectWithTolerance(bgr, true);
        }

        // 全图检测独立执行，角标识别成功不会阻止其余位置继续扫描。
        Mat globalMask = detectGlobalWatermarkMask(bgr);
        max(mask, globalMask, mask);
        globalMask.release();
        return mask;
    }

    private Mat detectWithTolerance(Mat bgr, boolean loose) {
        int h = bgr.rows();
        int w = bgr.cols();
        int y0 = (int) (h * (loose ? 0.70 : 0.78));

        // [x0, ry0, x1, ry1, side]  side: 1=right, 0=left
        int[][] regions = {
            {(int) (w * (loose ? 0.45 : 0.55)), y0, w, h, 1},   // 右下角
            {0, y0, (int) (w * (loose ? 0.55 : 0.45)), h, 0},    // 左下角
        };

        Mat mask = Mat.zeros(h, w, CV_8UC1).asMat();
        for (int[] r : regions) {
            int x0 = r[0], ry0 = r[1], x1 = r[2], ry1 = r[3];
            String side = r[4] == 1 ? "right" : "left";
            Rect roi = new Rect(x0, ry0, x1 - x0, ry1 - ry0);
            Mat localBgr = new Mat(bgr, roi);
            Mat local = findWatermarkLine(localBgr, h, w, side, loose);
            localBgr.release();
            if (local != null) {
                Mat region = mask.apply(roi);
                max(region, local, region);
                region.release();
                local.release();
            }
        }
        return mask;
    }

    /** 全图检测：白色、局部亮色、局部暗色文字分别识别，避免不同候选相互粘连。 */
    private Mat detectGlobalWatermarkMask(Mat bgr) {
        int h = bgr.rows();
        int w = bgr.cols();
        Mat result = Mat.zeros(h, w, CV_8UC1).asMat();
        if (h < 24 || w < 24) return result;

        Mat gray = new Mat();
        cvtColor(bgr, gray, COLOR_BGR2GRAY);
        int kernelSize = Math.max(15, Math.min(61, ((int) Math.round(Math.min(h, w) * 0.04)) | 1));
        Mat kernel = getStructuringElement(MORPH_ELLIPSE,
            new org.bytedeco.opencv.opencv_core.Size(kernelSize, kernelSize));
        Mat brightDetails = new Mat();
        Mat darkDetails = new Mat();
        morphologyEx(gray, brightDetails, MORPH_TOPHAT, kernel);
        morphologyEx(gray, darkDetails, MORPH_BLACKHAT, kernel);
        gray.release();
        kernel.release();

        // 暗色水印只保留低饱和度候选，减少彩色景物边缘造成的误检。
        Mat hsv = new Mat();
        cvtColor(bgr, hsv, COLOR_BGR2HSV);
        MatVector hsvChannels = new MatVector();
        split(hsv, hsvChannels);
        Mat saturation = hsvChannels.get(1).clone();
        hsv.release();
        for (int i = 0; i < 3; i++) hsvChannels.get(i).release();

        String[] kinds = {"white", "bright", "dark"};
        for (String kind : kinds) {
            for (int pass = 0; pass < 2; pass++) {
                boolean loose = pass == 1;
                Mat candidates = createGlobalCandidates(bgr, brightDetails, darkDetails, saturation, kind, loose);
                String mode = "bright".equals(kind) ? "adaptive" : "auto";
                Mat detected = buildTextMask(candidates, h, w, mode, loose);
                candidates.release();
                if (detected != null) {
                    max(result, detected, result);
                    detected.release();
                    break;  // 当前通道已识别成功，无需再放宽；其余通道仍继续扫描。
                }
            }
        }

        brightDetails.release();
        darkDetails.release();
        saturation.release();
        return result;
    }

    /** 生成某一种全图检测通道的二值候选图。 */
    private Mat createGlobalCandidates(Mat bgr, Mat brightDetails, Mat darkDetails, Mat saturation,
                                       String kind, boolean loose) {
        if ("white".equals(kind)) {
            Mat white = new Mat();
            Mat lower = new Mat(1, 1, CV_8UC3);
            Mat upper = new Mat(1, 1, CV_8UC3);
            int whiteMin = loose ? 110 : 150;
            lower.ptr(0).put(new byte[]{(byte) whiteMin, (byte) whiteMin, (byte) whiteMin});
            upper.ptr(0).put(new byte[]{(byte) 255, (byte) 255, (byte) 255});
            inRange(bgr, lower, upper, white);
            lower.release();
            upper.release();
            return white;
        }

        Mat binary = new Mat();
        threshold("bright".equals(kind) ? brightDetails : darkDetails, binary,
            loose ? 10 : 18, 255, THRESH_BINARY);
        if ("bright".equals(kind)) return binary;

        Mat neutral = new Mat();
        threshold(saturation, neutral, loose ? 95 : 75, 255, THRESH_BINARY_INV);
        Mat filtered = new Mat();
        bitwise_and(binary, neutral, filtered);
        binary.release();
        neutral.release();
        return filtered;
    }

    /** 在底部条带中查找白色角标文字，返回局部蒙版或 null。 */
    private Mat findWatermarkLine(Mat roiBgr, int fullH, int fullW, String side, boolean loose) {
        int rh = roiBgr.rows();
        int rw = roiBgr.cols();
        if (rh < 24 || rw < 24) return null;

        int whiteMin = loose ? 110 : 150;
        Mat white = new Mat();
        Mat lower = new Mat(1, 1, CV_8UC3);
        Mat upper = new Mat(1, 1, CV_8UC3);
        upper.ptr(0).put(new byte[]{(byte) 255, (byte) 255, (byte) 255});
        lower.ptr(0).put(new byte[]{(byte) whiteMin, (byte) whiteMin, (byte) whiteMin});
        inRange(roiBgr, lower, upper, white);
        lower.release();
        upper.release();

        Mat opened = new Mat();
        Mat kernel = getStructuringElement(MORPH_RECT, new org.bytedeco.opencv.opencv_core.Size(2, 2));
        morphologyEx(white, opened, MORPH_OPEN, kernel);
        white.release();
        kernel.release();
        Mat mask = buildTextMask(opened, fullH, fullW, side, loose);
        opened.release();
        return mask;
    }

    /** 将候选像素按文字行聚类，并按角标或全图规则筛选。 */
    private Mat buildTextMask(Mat candidates, int fullH, int fullW, String side, boolean loose) {
        int rh = candidates.rows();
        int rw = candidates.cols();
        Mat labels = new Mat();
        Mat stats = new Mat();
        Mat centroids = new Mat();
        int num = connectedComponentsWithStats(candidates, labels, stats, centroids, 8, CV_32S);
        labels.release();
        centroids.release();
        if (num <= 1) {
            stats.release();
            return null;
        }

        // 连通域尺寸/面积门槛（宽松模式允许更小的字号）
        int minArea = loose ? 18 : 40;
        double minH = fullH * (loose ? 0.006 : 0.012);
        double maxH = ("auto".equals(side) || "adaptive".equals(side))
            ? fullH * (loose ? 0.16 : 0.14)
            : fullH * (loose ? 0.10 : 0.06);
        int minComps = loose ? 2 : 3;

        // 解析连通域统计：每行 [x, y, w, h, area]（stats 为 CV_32S）
        List<int[]> comps = new ArrayList<>();
        IntIndexer sIdx = stats.createIndexer();
        try {
            for (int i = 1; i < num; i++) {
                int x = sIdx.get(i, 0);
                int y = sIdx.get(i, 1);
                int cw = sIdx.get(i, 2);
                int ch = sIdx.get(i, 3);
                int area = sIdx.get(i, 4);
                if (area < minArea || ch < minH || ch > maxH) continue;
                comps.add(new int[]{x, y, cw, ch});
            }
        } finally {
            sIdx.release();
        }
        stats.release();
        if (comps.size() < minComps) return null;

        // 按垂直中心聚类成"文字行"：只要求中心线接近、水平间距不大，
        // 不强制字符高度一致，避免中英文混排（字高不同）时把一行拆成几段、只涂掉一部分。
        boolean[] used = new boolean[comps.size()];
        List<int[]> lines = new ArrayList<>();   // [x1, y1, x2, y2, 字符数, 行高]
        for (int i = 0; i < comps.size(); i++) {
            if (used[i]) continue;
            int[] c0 = comps.get(i);
            int cy = c0[1] + c0[3] / 2;
            int x1 = c0[0], x2 = c0[0] + c0[2];
            int y1 = c0[1], y2 = c0[1] + c0[3];
            int lineH = c0[3];
            int count = 1;
            used[i] = true;
            boolean changed = true;
            while (changed) {
                changed = false;
                int band = Math.max(3, (int) (lineH * 0.6));
                for (int k = 0; k < comps.size(); k++) {
                    if (used[k]) continue;
                    int[] c = comps.get(k);
                    int kcy = c[1] + c[3] / 2;
                    if (Math.abs(kcy - cy) > band) continue;
                    int gap = Math.max(0, Math.max(c[0] - x2, x1 - (c[0] + c[2])));
                    if (gap > 3.5 * Math.max(lineH, c[3])) continue;
                    x1 = Math.min(x1, c[0]);
                    x2 = Math.max(x2, c[0] + c[2]);
                    y1 = Math.min(y1, c[1]);
                    y2 = Math.max(y2, c[1] + c[3]);
                    lineH = Math.max(lineH, c[3]);
                    count++;
                    used[k] = true;
                    changed = true;
                }
            }
            lines.add(new int[]{x1, y1, x2, y2, count, lineH});
        }

        // 合并同一行被拆开的片段：中英文混排字高不一致、或个别字符笔画太细未被检出时，
        // 一行文字会断成几段，直接按段涂抹会在中间留下残影，这里先把相邻片段合并。
        boolean merged = true;
        while (merged) {
            merged = false;
            for (int i = 0; i < lines.size() && !merged; i++) {
                for (int j = i + 1; j < lines.size(); j++) {
                    int[] a = lines.get(i);
                    int[] b = lines.get(j);
                    int overlap = Math.min(a[3], b[3]) - Math.max(a[1], b[1]);
                    int minLineH = Math.min(a[3] - a[1], b[3] - b[1]);
                    if (minLineH <= 0 || overlap < 0.5 * minLineH) continue;
                    int gap = Math.max(0, Math.max(b[0] - a[2], a[0] - b[2]));
                    if (gap > 4 * Math.max(a[5], b[5])) continue;
                    a[0] = Math.min(a[0], b[0]);
                    a[1] = Math.min(a[1], b[1]);
                    a[2] = Math.max(a[2], b[2]);
                    a[3] = Math.max(a[3], b[3]);
                    a[4] = a[4] + b[4];
                    a[5] = Math.max(a[5], b[5]);
                    lines.remove(j);
                    merged = true;
                    break;
                }
            }
        }

        int margin = (int) (fullW * (loose ? 0.25 : 0.15));
        double minWidthRatio = loose ? 0.03 : 0.04;
        double widthPerChar = loose ? 2.5 : 4.0;
        // 距底边的允许距离：按 ROI 高度与整图高度共同放宽，避免误杀
        double bottomAllow = Math.max(rh * (loose ? 0.40 : 0.30), fullH * (loose ? 0.08 : 0.05));
        int edgeX = (int) (fullW * (loose ? 0.28 : 0.22));
        int edgeY = (int) (fullH * (loose ? 0.28 : 0.22));
        Mat mask = Mat.zeros(rh, rw, CV_8UC1).asMat();
        Mat white255 = new Mat(1, 1, CV_8UC1, new Scalar(255));
        boolean found = false;

        for (int i = 0; i < lines.size(); i++) {
            int[] line = lines.get(i);
            int xs1 = line[0], ys1 = line[1], xs2 = line[2], ys2 = line[3];
            int count = line[4], lineH = line[5];
            int lineWidth = xs2 - xs1;
            if (count < minComps || lineWidth < Math.max(widthPerChar * lineH, minWidthRatio * fullW)) continue;
            if (lineWidth > fullW * 0.85) continue;

            boolean accepted;
            if ("auto".equals(side) || "adaptive".equals(side)) {
                // 全图模式接受任意边缘、图片中央，以及在不同位置重复出现的文字行。
                // 局部亮色通道不接受单纯的边缘候选，避免把四角高光当成水印。
                boolean nearEdge = !"adaptive".equals(side)
                    && (xs1 <= edgeX || rw - xs2 <= edgeX || ys1 <= edgeY || rh - ys2 <= edgeY);
                double centerX = (xs1 + xs2) / 2.0;
                double centerY = (ys1 + ys2) / 2.0;
                boolean central = centerX >= fullW * 0.18 && centerX <= fullW * 0.82
                    && centerY >= fullH * 0.18 && centerY <= fullH * 0.82
                    && lineWidth >= fullW * 0.08;
                boolean repeated = false;
                for (int j = 0; j < lines.size(); j++) {
                    if (i == j) continue;
                    int[] other = lines.get(j);
                    int otherWidth = other[2] - other[0];
                    int maxHeight = Math.max(lineH, other[5]);
                    if (Math.abs(lineH - other[5]) > maxHeight * 0.35) continue;
                    if (otherWidth < lineWidth * 0.5 || otherWidth > lineWidth * 2.0) continue;
                    double distance = Math.abs((ys1 + ys2 - other[1] - other[3]) / 2.0);
                    if (distance >= maxHeight * 1.5) {
                        repeated = true;
                        break;
                    }
                }
                accepted = nearEdge || central || repeated;
            } else {
                boolean nearEdge = "right".equals(side) ? (rw - xs2) <= margin : xs1 <= margin;
                accepted = nearEdge && (rh - ys2) <= bottomAllow;
            }
            if (!accepted) continue;

            // 整行外接矩形按各自字高外扩，既覆盖抗锯齿细笔画，也避免大小不同的水印互相影响。
            int padding = Math.max(3, (int) Math.round(lineH * 0.28));
            int rx1 = Math.max(0, xs1 - padding);
            int ry1 = Math.max(0, ys1 - padding);
            int rx2 = Math.min(rw, xs2 + padding);
            int ry2 = Math.min(rh, ys2 + padding);
            Mat view = mask.apply(new Rect(rx1, ry1, Math.max(1, rx2 - rx1), Math.max(1, ry2 - ry1)));
            view.setTo(white255);
            view.release();
            found = true;
        }

        white255.release();
        if (!found) {
            mask.release();
            return null;
        }
        return mask;
    }

    /** 便捷重载：从 MultipartFile 读取字节。 */
    public byte[] readBytes(MultipartFile file) throws IOException {
        return file.getBytes();
    }
}
