package cn.iocoder.yudao.module.review.framework.client;

import cn.iocoder.yudao.module.review.framework.config.ReviewSidecarProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * smart-review-poc HTTP 客户端
 *
 * <p>只做能力代理：创建任务（multipart）、查询任务、导出报告。
 * 鉴权、租户、文件与记录留存由 Java 侧负责。
 *
 * @author 吴皓
 */
@Component
@Slf4j
public class ReviewSidecarClient {

    @Resource
    private ReviewSidecarProperties properties;

    private RestTemplate normalRestTemplate;
    private RestTemplate uploadRestTemplate;

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory normal = new SimpleClientHttpRequestFactory();
        normal.setConnectTimeout(properties.getConnectTimeoutMs());
        normal.setReadTimeout(properties.getReadTimeoutMs());
        this.normalRestTemplate = new RestTemplate(normal);

        SimpleClientHttpRequestFactory upload = new SimpleClientHttpRequestFactory();
        upload.setConnectTimeout(properties.getConnectTimeoutMs());
        upload.setReadTimeout(properties.getUploadReadTimeoutMs());
        this.uploadRestTemplate = new RestTemplate(upload);
    }

    /**
     * 创建审查任务（multipart 转发）
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createTask(String type, String project, String sectionName, String company,
                                          String bidMethod, String category, String taskType,
                                          MultipartFile[] files, Long tenantId, Long userId) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("type", type);
        form.add("project", nullToEmpty(project));
        form.add("section_name", nullToEmpty(sectionName));
        form.add("company", nullToEmpty(company));
        form.add("bid_method", nullToEmpty(bidMethod));
        form.add("category", nullToEmpty(category));
        form.add("task_type", nullToEmpty(taskType));
        for (MultipartFile file : files) {
            try {
                final String filename = file.getOriginalFilename() == null ? "upload.bin" : file.getOriginalFilename();
                form.add("files", new ByteArrayResource(file.getBytes()) {
                    @Override
                    public String getFilename() {
                        return filename;
                    }
                });
            } catch (IOException e) {
                throw new IllegalStateException("读取上传文件失败：" + file.getOriginalFilename(), e);
            }
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("X-Tenant-Id", String.valueOf(tenantId == null ? 1L : tenantId));
        headers.set("X-User-Id", String.valueOf(userId == null ? 1L : userId));

        String url = properties.getBaseUrl() + "/api/tasks";
        return uploadRestTemplate.postForObject(url, new HttpEntity<>(form, headers), Map.class);
    }

    /**
     * 查询任务详情
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getTask(String taskId) {
        String url = properties.getBaseUrl() + "/api/tasks/" + taskId;
        return normalRestTemplate.getForObject(url, Map.class);
    }

    /**
     * 导出报告（md/json 原始内容）
     */
    public byte[] getReport(String taskId, String format) {
        String url = properties.getBaseUrl() + "/api/tasks/" + taskId + "/report?format=" + format;
        ResponseEntity<byte[]> resp = normalRestTemplate.exchange(url, HttpMethod.GET, null, byte[].class);
        return resp.getBody();
    }

    /**
     * 获取原始上传文件（用于前端展示源文件而非解析结果）
     */
    public ResponseEntity<byte[]> getFile(String taskId) {
        String url = properties.getBaseUrl() + "/api/tasks/" + taskId + "/file";
        return uploadRestTemplate.exchange(url, HttpMethod.GET, null, byte[].class);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
