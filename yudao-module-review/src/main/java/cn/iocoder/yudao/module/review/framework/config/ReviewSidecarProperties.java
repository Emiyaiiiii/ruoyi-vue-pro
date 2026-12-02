package cn.iocoder.yudao.module.review.framework.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 智能审查侧车（smart-review-poc）配置
 *
 * @author 吴皓
 */
@Data
@Component
@ConfigurationProperties(prefix = "yudao.review.sidecar")
public class ReviewSidecarProperties {

    /** 侧车地址，例如 http://127.0.0.1:8200 */
    private String baseUrl = "http://127.0.0.1:8200";

    /** 是否启用（关闭后接口直接返回不可用） */
    private Boolean enabled = true;

    /** 连接超时（毫秒） */
    private Integer connectTimeoutMs = 5000;

    /** 普通请求读取超时（毫秒） */
    private Integer readTimeoutMs = 60000;

    /** 上传/创建任务读取超时（毫秒），文件解析入队可能较慢 */
    private Integer uploadReadTimeoutMs = 300000;
}
