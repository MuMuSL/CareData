package com.health.monitor.utils;

import com.health.monitor.entity.HealthRecord;
import java.math.BigDecimal;

public class HealthEvaluator {

    // 心率正常范围
    private static final int HR_LOW_DANGER   = 50;
    private static final int HR_LOW_WARNING  = 60;
    private static final int HR_HIGH_WARNING = 100;
    private static final int HR_HIGH_DANGER  = 120;

    // 血氧正常范围
    private static final double SPO2_DANGER  = 90.0;
    private static final double SPO2_WARNING = 95.0;

    /**
     * 评估健康状态：normal / warning / danger
     */
    public static String evaluateStatus(int heartRate, BigDecimal spo2) {
        double spo2Val = spo2.doubleValue();

        if (heartRate >= HR_HIGH_DANGER || heartRate <= HR_LOW_DANGER || spo2Val < SPO2_DANGER) {
            return "danger";
        }
        if (heartRate >= HR_HIGH_WARNING || heartRate <= HR_LOW_WARNING || spo2Val < SPO2_WARNING) {
            return "warning";
        }
        return "normal";
    }

    /**
     * 计算健康评分 0-100
     */
    public static int calcHealthScore(BigDecimal avgHeartRate, BigDecimal avgSpo2) {
        int score = 100;
        double hr   = avgHeartRate.doubleValue();
        double spo2 = avgSpo2.doubleValue();

        // 心率扣分
        if (hr < HR_LOW_WARNING || hr > HR_HIGH_WARNING) score -= 20;
        else if (hr < 65 || hr > 90) score -= 10;

        // 血氧扣分
        if (spo2 < SPO2_DANGER) score -= 30;
        else if (spo2 < SPO2_WARNING) score -= 15;
        else if (spo2 < 97.0) score -= 5;

        return Math.max(score, 0);
    }

    /**
     * 根据评分返回等级
     */
    public static String scoreToLevel(int score) {
        if (score >= 90) return "excellent";
        if (score >= 75) return "good";
        if (score >= 60) return "fair";
        return "poor";
    }

    /**
     * 生成健康建议文本
     */
    public static String generateSuggestions(int heartRate, BigDecimal spo2, int score) {
        StringBuilder sb = new StringBuilder();
        double hr    = heartRate;
        double spo2v = spo2.doubleValue();

        if (hr > HR_HIGH_WARNING) {
            sb.append("您的心率偏高（").append((int)hr).append(" BPM），建议：\n");
            sb.append("• 避免剧烈运动，充分休息；\n");
            sb.append("• 保持情绪平稳，减少压力；\n");
            sb.append("• 若持续偏高，建议及时就医。\n\n");
        } else if (hr < HR_LOW_WARNING) {
            sb.append("您的心率偏低（").append((int)hr).append(" BPM），建议：\n");
            sb.append("• 适当进行有氧运动（如散步），增强心肺功能；\n");
            sb.append("• 注意保暖，避免寒冷刺激；\n");
            sb.append("• 若感到乏力、头晕，请及时就医。\n\n");
        } else {
            sb.append("您的心率（").append((int)hr).append(" BPM）处于正常范围，继续保持良好生活习惯。\n\n");
        }

        if (spo2v < SPO2_DANGER) {
            sb.append("警告：血氧饱和度严重偏低（").append(spo2v).append("%），请立即就医！\n\n");
        } else if (spo2v < SPO2_WARNING) {
            sb.append("您的血氧饱和度偏低（").append(spo2v).append("%），建议：\n");
            sb.append("• 保持通风良好的环境；\n");
            sb.append("• 避免过度疲劳；\n");
            sb.append("• 如有持续不适请就医检查。\n\n");
        } else {
            sb.append("您的血氧饱和度（").append(spo2v).append("%）良好，维持正常呼吸节律即可。\n\n");
        }

        sb.append("综合健康评分：").append(score).append("/100\n");
        if (score >= 90) sb.append("您的健康状况极佳，继续保持！");
        else if (score >= 75) sb.append("您的健康状况良好，注意规律作息和适量运动。");
        else if (score >= 60) sb.append("您的健康状况一般，建议加强关注并适当调整生活习惯。");
        else sb.append("您的健康状况需要重视，建议尽快前往医院进行专业检查。");

        return sb.toString();
    }
}