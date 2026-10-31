package com.panzipool.api.web.event.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;

/**
 * 站点访问统计 DTO（今日与累计访问人次）。
 */
@Schema(description = "站点访问统计")
@Data
@AllArgsConstructor
@JsonPropertyOrder({"today_pv", "total_pv", "stat_date"})
public class SiteStatsDTO {

    @Schema(description = "今日访问人次（PV）", example = "128")
    @JsonProperty("today_pv")
    private Long todayPv;

    @Schema(description = "累计访问人次（PV）", example = "10240")
    @JsonProperty("total_pv")
    private Long totalPv;

    @Schema(description = "统计日期", example = "2026-10-31")
    @JsonProperty("stat_date")
    private LocalDate statDate;
}
