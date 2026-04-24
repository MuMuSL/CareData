package com.health.monitor.controller;

import com.health.monitor.dto.HealthRecordDTO;
import com.health.monitor.entity.HealthRecord;
import com.health.monitor.entity.HealthReport;
import com.health.monitor.service.HealthService;
import com.health.monitor.vo.Result;
import com.health.monitor.vo.WeeklyChartVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final HealthService healthService;

    /** 上传一条健康数据 */
    @PostMapping("/record")
    public Result<HealthRecord> saveRecord(@Valid @RequestBody HealthRecordDTO dto,
                                           HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.saveRecord(userId, dto));
    }

    /** 外部页面推送实时健康数据（心率、血氧、体温），新增一条记录 */
    @PostMapping("/push")
    public Result<HealthRecord> pushRecord(@Valid @RequestBody HealthRecordDTO dto,
                                           HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.saveRecord(userId, dto));
    }

    /** 获取最近N条记录 */
    @GetMapping("/records")
    public Result<List<HealthRecord>> getRecent(@RequestParam(defaultValue = "20") int limit,
                                                HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.getRecentRecords(userId, limit));
    }

    /** 生成（或刷新）今日健康报告 */
    @PostMapping("/report/generate")
    public Result<HealthReport> generateReport(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.generateReport(userId));
    }

    /** 获取最新报告 */
    @GetMapping("/report/latest")
    public Result<HealthReport> getLatestReport(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.getLatestReport(userId));
    }

    /** 获取一周图表数据 */
    @GetMapping("/weekly-chart")
    public Result<WeeklyChartVO> weeklyChart(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(healthService.getWeeklyChart(userId));
    }

    /** 导出健康记录为CSV */
    @GetMapping("/export-csv")
    public void exportCsv(@RequestParam(defaultValue = "100") int limit,
                           HttpServletRequest request,
                           HttpServletResponse response) throws Exception {
        Long userId = (Long) request.getAttribute("currentUserId");
        List<HealthRecord> records = healthService.getRecentRecords(userId, limit);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=health_records.csv");
        response.getOutputStream().write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}); // UTF-8 BOM

        var writer = response.getWriter();
        writer.println("记录时间,心率(BPM),血氧(%),体温(°C),状态");
        for (HealthRecord r : records) {
            writer.printf("%s,%d,%s,%s,%s%n",
                    r.getRecordTime(), r.getHeartRate(), r.getSpo2(),
                    r.getTemperature() != null ? r.getTemperature() : "",
                    r.getStatus());
        }
        writer.flush();
    }
}