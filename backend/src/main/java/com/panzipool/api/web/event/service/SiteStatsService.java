package com.panzipool.api.web.event.service;

import com.panzipool.api.web.event.dao.SiteVisitorDailyRepository;
import com.panzipool.api.web.event.dto.SiteStatsDTO;
import com.panzipool.api.web.event.entity.SiteVisitorDaily;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 站点访问统计服务。
 *
 * <p>数据来源为 {@code site_visitor_daily} 表，其 {@code pv} 由匿名 page_view
 * 事件实时累加（见 {@code EventServiceImpl#updateSiteVisitorDailyPv}）。</p>
 */
@Service
@RequiredArgsConstructor
public class SiteStatsService {

    private final SiteVisitorDailyRepository siteVisitorDailyRepository;

    /**
     * 查询今日访问人次与累计访问人次。
     */
    public SiteStatsDTO getSiteStats() {
        LocalDate today = LocalDate.now();
        long todayPv = siteVisitorDailyRepository.findByStatDate(today)
                .map(SiteVisitorDaily::getPv)
                .orElse(0L);
        long totalPv = siteVisitorDailyRepository.sumPv();
        return new SiteStatsDTO(todayPv, totalPv, today);
    }
}
