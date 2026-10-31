package com.panzipool.api.web.event.controller;

import com.panzipool.api.common.ApiResponse;
import com.panzipool.api.web.event.dto.SiteStatsDTO;
import com.panzipool.api.web.event.service.SiteStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站点访问统计控制器。
 *
 * <p>所有路径自动携带 {@code /api/v1} 前缀（由 {@code server.servlet.context-path} 配置），
 * 因此 {@code @RequestMapping("/stats")} 对应实际路径 {@code /api/v1/stats}。</p>
 *
 * <p>提供以下接口：</p>
 * <ul>
 *   <li>{@code GET /stats/site} —— 今日访问人次与累计访问人次</li>
 * </ul>
 */
@Tag(name = "Stats", description = "站点访问统计")
@RestController
@RequestMapping("/stats")
public class SiteStatsController {

    private final SiteStatsService siteStatsService;

    public SiteStatsController(SiteStatsService siteStatsService) {
        this.siteStatsService = siteStatsService;
    }

    @Operation(summary = "站点访问统计", description = "返回今日访问人次与累计访问人次（PV）")
    @GetMapping("/site")
    public ApiResponse<SiteStatsDTO> getSiteStats() {
        return ApiResponse.success(siteStatsService.getSiteStats());
    }
}
