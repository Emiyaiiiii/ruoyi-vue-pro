package cn.iocoder.yudao.module.review.controller.admin.record;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.review.controller.admin.record.vo.ReviewRecordPageReqVO;
import cn.iocoder.yudao.module.review.dal.dataobject.record.ReviewRecordDO;
import cn.iocoder.yudao.module.review.service.record.ReviewRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

/**
 * 管理后台 - 智能审查
 *
 * <p>轻量代理 smart-review-poc：Java 负责登录、租户、文件与记录，审查能力由 Python 侧车提供。
 *
 * @author 吴皓
 */
@Tag(name = "管理后台 - 智能审查")
@RestController
@RequestMapping("/review/task")
public class ReviewRecordController {

    @Resource
    private ReviewRecordService reviewRecordService;

    @PostMapping("/create")
    @Operation(summary = "创建审查任务")
    public CommonResult<Map<String, Object>> createTask(
            @RequestParam("type") String type,
            @RequestParam(value = "project", required = false) String project,
            @RequestParam(value = "section_name", required = false) String sectionName,
            @RequestParam(value = "company", required = false) String company,
            @RequestParam(value = "bid_method", required = false) String bidMethod,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "task_type", required = false) String taskType,
            @RequestParam(value = "files", required = false) MultipartFile[] files) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        return success(reviewRecordService.createTask(type, project, sectionName, company,
                bidMethod, category, taskType, files, userId));
    }

    @GetMapping("/get")
    @Operation(summary = "获得审查记录详情")
    public CommonResult<Map<String, Object>> getRecord(@RequestParam("id") Long id) {
        return success(reviewRecordService.getRecord(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得审查记录分页")
    public CommonResult<PageResult<Map<String, Object>>> getRecordPage(ReviewRecordPageReqVO reqVO) {
        PageResult<ReviewRecordDO> page = reviewRecordService.getRecordPage(reqVO);
        List<Map<String, Object>> list = convertList(page.getList(), this::toListItem);
        return success(new PageResult<>(list, page.getTotal()));
    }

    @GetMapping("/stats")
    @Operation(summary = "获得审查统计")
    public CommonResult<Map<String, Object>> getStats(@RequestParam("type") String type) {
        return success(reviewRecordService.getStats(type));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除审查记录")
    public CommonResult<Boolean> deleteRecord(@RequestParam("id") Long id) {
        reviewRecordService.deleteRecord(id);
        return success(true);
    }

    @GetMapping("/report")
    @Operation(summary = "导出审查报告")
    public ResponseEntity<byte[]> getReport(@RequestParam("id") Long id,
                                            @RequestParam(value = "format", defaultValue = "docx") String format) {
        Map<String, Object> record = reviewRecordService.getRecord(id);
        byte[] content = reviewRecordService.getReport(id, format);
        MediaType mediaType;
        String extension;
        if ("json".equalsIgnoreCase(format)) {
            mediaType = MediaType.APPLICATION_JSON;
            extension = "json";
        } else if ("md".equalsIgnoreCase(format)) {
            mediaType = MediaType.valueOf("text/markdown; charset=UTF-8");
            extension = "md";
        } else {
            mediaType = MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            extension = "docx";
        }
        String filename = buildReportFilename(record, extension);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(content);
    }

    /**
     * 报告统一命名：项目名称_审查类型报告.扩展名
     */
    private static String buildReportFilename(Map<String, Object> record, String extension) {
        String project = record.get("project") == null ? "" : String.valueOf(record.get("project"));
        String type = record.get("type") == null ? "" : String.valueOf(record.get("type"));
        String label = switch (type) {
            case "bid" -> "招标文件智能审查报告";
            case "price" -> "最高投标限价智能审查报告";
            case "contract" -> "合同智能审查报告";
            default -> "智能审查报告";
        };
        String safeProject = project.replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("\\s+", " ")
                .trim();
        if (safeProject.isEmpty()) {
            safeProject = "项目";
        }
        return safeProject + "_" + label + "." + extension;
    }

    @GetMapping("/file")
    @Operation(summary = "预览审查原始文件")
    public ResponseEntity<byte[]> getOriginalFile(@RequestParam("id") Long id) {
        ResponseEntity<byte[]> sidecar = reviewRecordService.getOriginalFile(id);
        MediaType contentType = sidecar.getHeaders().getContentType();
        return ResponseEntity.ok()
                .contentType(contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .body(sidecar.getBody());
    }

    private Map<String, Object> toListItem(ReviewRecordDO record) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", record.getId());
        item.put("taskId", record.getTaskId());
        item.put("type", record.getType());
        item.put("project", record.getProject());
        item.put("sectionName", record.getSectionName());
        item.put("company", record.getCompany());
        item.put("bidMethod", record.getBidMethod());
        item.put("category", record.getCategory());
        item.put("taskType", record.getTaskType());
        item.put("status", record.getStatus());
        item.put("progress", record.getProgress());
        item.put("engine", record.getEngine());
        item.put("error", record.getError());
        item.put("createTime", record.getCreateTime());
        item.put("result", buildResultText(record));
        return item;
    }

    private String buildResultText(ReviewRecordDO record) {
        if (!"DONE".equals(record.getStatus())) {
            return "—";
        }
        Map<String, Object> task = record.getTaskJson() == null
                ? java.util.Collections.emptyMap() : JsonUtils.parseMap(record.getTaskJson());
        Object summaryObj = task.get("summary");
        @SuppressWarnings("unchecked")
        Map<String, Object> summary = summaryObj instanceof Map
                ? (Map<String, Object>) summaryObj : java.util.Collections.emptyMap();
        // 限价评审的结论是整份文件通过 / 未通过，而不是问题条数
        if ("price".equals(record.getType())) {
            Object priceResult = summary.get("priceResult");
            return priceResult == null ? "已完成" : String.valueOf(priceResult);
        }
        Long total = asLong(summary.get("total"));
        if (total == null) {
            return "已完成";
        }
        return "发现 " + total + " 项问题（高风险 " + asLong(summary.get("high")) + " · 中风险 "
                + asLong(summary.get("mid")) + " · 低风险 " + asLong(summary.get("low")) + "）";
    }

    private static Long asLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
