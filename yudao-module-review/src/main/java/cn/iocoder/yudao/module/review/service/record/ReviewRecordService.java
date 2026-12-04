package cn.iocoder.yudao.module.review.service.record;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.review.controller.admin.record.vo.ReviewRecordPageReqVO;
import cn.iocoder.yudao.module.review.dal.dataobject.record.ReviewRecordDO;
import cn.iocoder.yudao.module.review.dal.mysql.record.ReviewRecordMapper;
import cn.iocoder.yudao.module.review.framework.client.ReviewSidecarClient;
import cn.iocoder.yudao.module.review.framework.config.ReviewSidecarProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 智能审查记录服务
 *
 * @author 吴皓
 */
@Service
@Slf4j
public class ReviewRecordService {

    private static final String STATUS_QUEUED = "QUEUED";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_DONE = "DONE";
    private static final String STATUS_FAILED = "FAILED";

    private static final Map<String, String> TYPE_LABELS = Map.of(
            "bid", "招标文件智能审查",
            "price", "最高投标限价智能评审",
            "contract", "合同智能评审");

    @Resource
    private ReviewRecordMapper reviewRecordMapper;

    @Resource
    private ReviewSidecarClient reviewSidecarClient;

    @Resource
    private ReviewSidecarProperties sidecarProperties;

    /**
     * 创建审查任务：文件转发侧车，记录留存到 review_record
     */
    public Map<String, Object> createTask(String type, String project, String sectionName, String company,
                                          String bidMethod, String category, String taskType,
                                          MultipartFile[] files, Long userId) {
        if (!sidecarProperties.getEnabled()) {
            throw new IllegalStateException("智能审查服务未启用");
        }
        if (type == null || !TYPE_LABELS.containsKey(type)) {
            throw new IllegalArgumentException("审查类型必须是 bid/price/contract");
        }
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("至少上传一个文件");
        }

        List<String> names = new ArrayList<>();
        for (MultipartFile file : files) {
            names.add(file.getOriginalFilename());
        }

        // 先落库（QUEUED），保证即使侧车不可用，前端也能看到审查记录
        ReviewRecordDO record = ReviewRecordDO.builder()
                .type(type)
                .project(project)
                .sectionName(sectionName)
                .company(company)
                .bidMethod(bidMethod)
                .category(category)
                .taskType(taskType)
                .status(STATUS_QUEUED)
                .progress(0)
                .fileNames(JsonUtils.toJsonString(names))
                .build();
        reviewRecordMapper.insert(record);

        // 再转发侧车；失败则把记录标记为 FAILED 并回填错误，仍保留记录
        Long tenantId = TenantContextHolder.getTenantId();
        String taskId = null;
        try {
            Map<String, Object> created = reviewSidecarClient.createTask(
                    type, project, sectionName, company, bidMethod, category, taskType, files, tenantId, userId);
            taskId = created != null && created.get("taskId") != null
                    ? String.valueOf(created.get("taskId")) : null;
            record.setTaskId(taskId);
            record.setStatus(String.valueOf(created == null ? STATUS_QUEUED : created.getOrDefault("status", STATUS_QUEUED)));
        } catch (Exception e) {
            log.warn("[review] 调用侧车创建任务失败 err={}", e.getMessage());
            record.setStatus(STATUS_FAILED);
            record.setError(truncate(e.getMessage()));
        }
        reviewRecordMapper.updateById(record);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", record.getId());
        result.put("taskId", taskId);
        result.put("type", type);
        result.put("status", record.getStatus());
        return result;
    }

    /**
     * 查询记录详情：非终态时向侧车刷新一次进度与结果
     */
    public Map<String, Object> getRecord(Long id) {
        ReviewRecordDO record = getOwnedRecord(id);
        if (record.getTaskId() != null && !isTerminal(record.getStatus())) {
            refreshFromSidecar(record);
        }
        Map<String, Object> task = parseTaskJson(record.getTaskJson());
        Map<String, Object> result = new LinkedHashMap<>(task);
        result.put("recordId", record.getId());
        result.put("taskId", record.getTaskId());
        result.put("type", record.getType());
        result.put("typeLabel", TYPE_LABELS.getOrDefault(record.getType(), record.getType()));
        result.put("project", firstNonNull(task.get("project"), record.getProject()));
        result.put("sectionName", firstNonNull(task.get("sectionName"), record.getSectionName()));
        result.put("company", firstNonNull(task.get("company"), record.getCompany()));
        result.put("status", record.getStatus());
        result.put("progress", record.getProgress());
        result.put("engine", record.getEngine());
        result.put("error", record.getError());
        result.put("fileNames", JsonUtils.parseArray(record.getFileNames(), String.class));
        result.put("createTime", record.getCreateTime());
        return result;
    }

    /**
     * 分页查询
     */
    public PageResult<ReviewRecordDO> getRecordPage(ReviewRecordPageReqVO reqVO) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        // 上传后无需打开详情：查询列表前先刷新本类型未结束的任务
        syncPendingRecords(reqVO.getType(), userId, 10);
        LambdaQueryWrapperX<ReviewRecordDO> wrapper = new LambdaQueryWrapperX<ReviewRecordDO>()
                // 仅展示当前登录用户创建的记录，避免同租户用户互相看到审查内容
                .eq(ReviewRecordDO::getCreator, String.valueOf(userId))
                .eqIfPresent(ReviewRecordDO::getType, reqVO.getType())
                .eqIfPresent(ReviewRecordDO::getStatus, reqVO.getStatus())
                .likeIfPresent(ReviewRecordDO::getProject, reqVO.getProject());
        wrapper.orderByDesc(ReviewRecordDO::getId);
        return reviewRecordMapper.selectPage(reqVO, wrapper);
    }

    /**
     * 审查统计：按类型汇总记录数、状态分布、风险分布与工程类别分布
     *
     * <p>统计口径落在 Java 侧（review_record + 已回来的任务结果），Python 只负责算法执行。
     * 统计前先刷新未结束任务，保证用户上传后即使不打开详情，KPI 与图表也会自动推进。
     */
    public Map<String, Object> getStats(String type) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        syncPendingRecords(type, userId, 10);

        List<ReviewRecordDO> records = reviewRecordMapper.selectList(
                new LambdaQueryWrapperX<ReviewRecordDO>()
                        .eq(ReviewRecordDO::getCreator, String.valueOf(userId))
                        .eqIfPresent(ReviewRecordDO::getType, type));

        int year = java.time.LocalDate.now().getYear();
        Map<String, Object> stats = new LinkedHashMap<>();
        long total = records.size();
        long yearCount = records.stream()
                .filter(r -> r.getCreateTime() != null && r.getCreateTime().getYear() == year)
                .count();
        long queued = records.stream().filter(r -> STATUS_QUEUED.equals(r.getStatus())).count();
        long running = records.stream().filter(r -> STATUS_RUNNING.equals(r.getStatus())).count();
        long done = records.stream().filter(r -> STATUS_DONE.equals(r.getStatus())).count();
        long failed = records.stream().filter(r -> STATUS_FAILED.equals(r.getStatus())).count();

        Map<String, Long> categories = new LinkedHashMap<>();
        int high = 0, mid = 0, low = 0;
        // 限价：整份限价评审通过（全部指标通过）的记录数
        int passedRecords = 0;
        // 合同：格式核查项通过 / 总数，用于「格式符合率」
        int checkTotal = 0, checkPassed = 0;
        for (ReviewRecordDO record : records) {
            String category = record.getCategory();
            String name = category == null || category.isEmpty()
                    ? "未分类" : category.split("/")[0].trim();
            categories.merge(name, 1L, Long::sum);

            if (!STATUS_DONE.equals(record.getStatus())) {
                continue;
            }
            Map<String, Object> task = parseTaskJson(record.getTaskJson());
            Map<String, Object> summary = asMap(task.get("summary"));
            if ("price".equals(record.getType()) && "通过".equals(asString(summary.get("priceResult"), ""))) {
                passedRecords++;
            }
            if ("contract".equals(record.getType()) && summary.get("checks") instanceof List<?> checks) {
                for (Object item : checks) {
                    Map<String, Object> check = asMap(item);
                    if (check.isEmpty()) {
                        continue;
                    }
                    checkTotal++;
                    if ("通过".equals(asString(check.get("result"), ""))) {
                        checkPassed++;
                    }
                }
            }
            Object findingsObj = task.get("findings");
            if (!(findingsObj instanceof List<?> findings)) {
                continue;
            }
            for (Object item : findings) {
                Object level = asMap(item).get("riskLevel");
                if ("A".equals(level)) {
                    high++;
                } else if ("B".equals(level)) {
                    mid++;
                } else if ("C".equals(level)) {
                    low++;
                }
            }
        }

        List<Map<String, Object>> categoryList = new java.util.ArrayList<>();
        categories.forEach((name, value) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", name);
            item.put("value", value);
            categoryList.add(item);
        });

        Double passRate = null;
        if ("price".equals(type)) {
            passRate = percent(passedRecords, done);
        } else if ("contract".equals(type)) {
            passRate = percent(checkPassed, checkTotal);
        }

        stats.put("total", total);
        stats.put("year", yearCount);
        stats.put("queued", queued);
        stats.put("running", running);
        stats.put("done", done);
        stats.put("failed", failed);
        stats.put("passRate", passRate);
        stats.put("highRatio", percent(high, high + mid + low));
        Map<String, Object> risk = new LinkedHashMap<>();
        risk.put("high", high);
        risk.put("mid", mid);
        risk.put("low", low);
        stats.put("risk", risk);
        stats.put("categories", categoryList);
        return stats;
    }

    /**
     * 删除记录
     */
    public void deleteRecord(Long id) {
        getOwnedRecord(id);
        reviewRecordMapper.deleteById(id);
    }

    /**
     * 导出报告（仅 DONE 可用）
     */
    public byte[] getReport(Long id, String format) {
        ReviewRecordDO record = getOwnedRecord(id);
        if (record.getTaskId() == null) {
            throw new IllegalStateException("审查任务尚未创建");
        }
        if (!STATUS_DONE.equals(record.getStatus())) {
            throw new IllegalStateException("审查任务尚未完成");
        }
        return reviewSidecarClient.getReport(record.getTaskId(),
                format == null || format.isEmpty() ? "docx" : format);
    }

    /**
     * 获取审查原始文件（侧车 input 目录中的源文件）
     */
    public ResponseEntity<byte[]> getOriginalFile(Long id) {
        ReviewRecordDO record = getOwnedRecord(id);
        if (record.getTaskId() == null) {
            throw new IllegalStateException("审查任务尚未创建");
        }
        return reviewSidecarClient.getFile(record.getTaskId());
    }

    // ---------- 内部逻辑 ----------

    /**
     * 刷新本类型未结束的任务（QUEUED / RUNNING）
     *
     * <p>侧车任务在后台线程执行，Java 只在用户访问时按需拉取结果；
     * 列表 / 统计接口调用前统一同步一次，避免记录状态长期停留在「待审核」。
     */
    private void syncPendingRecords(String type, Long userId, int limit) {
        List<ReviewRecordDO> pending = reviewRecordMapper.selectList(
                new LambdaQueryWrapperX<ReviewRecordDO>()
                        .eq(ReviewRecordDO::getCreator, String.valueOf(userId))
                        .eqIfPresent(ReviewRecordDO::getType, type)
                        .in(ReviewRecordDO::getStatus, List.of(STATUS_QUEUED, STATUS_RUNNING))
                        .isNotNull(ReviewRecordDO::getTaskId)
                        .orderByDesc(ReviewRecordDO::getId)
                        .last("LIMIT " + Math.max(1, limit)));
        for (ReviewRecordDO record : pending) {
            refreshFromSidecar(record);
        }
    }

    /**
     * 查询并校验记录归属：仅创建人本人可访问，避免同租户用户越权查看/删除/下载
     */
    private ReviewRecordDO getOwnedRecord(Long id) {
        ReviewRecordDO record = reviewRecordMapper.selectById(id);
        if (record == null) {
            throw new IllegalArgumentException("审查记录不存在");
        }
        if (!Objects.equals(record.getCreator(), String.valueOf(SecurityFrameworkUtils.getLoginUserId()))) {
            throw new IllegalArgumentException("无权访问该审查记录");
        }
        return record;
    }

    private void refreshFromSidecar(ReviewRecordDO record) {
        try {
            Map<String, Object> task = reviewSidecarClient.getTask(record.getTaskId());
            if (task == null) {
                return;
            }
            record.setStatus(asString(task.get("status"), record.getStatus()));
            record.setProgress(asInt(task.get("progress"), record.getProgress()));
            record.setEngine(asString(task.get("engine"), record.getEngine()));
            record.setError(asString(task.get("error"), record.getError()));
            record.setTaskJson(JsonUtils.toJsonString(task));
            reviewRecordMapper.updateById(record);
        } catch (Exception e) {
            log.warn("[review] 刷新任务失败 taskId={} err={}", record.getTaskId(), e.getMessage());
        }
    }

    private static boolean isTerminal(String status) {
        return STATUS_DONE.equals(status) || STATUS_FAILED.equals(status);
    }

    private static Map<String, Object> parseTaskJson(String taskJson) {
        if (taskJson == null || taskJson.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return JsonUtils.parseMap(taskJson);
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private static String asString(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : java.util.Collections.emptyMap();
    }

    /** 计算百分比，保留 1 位小数；分母为 0 时返回 null（前端展示为「—」） */
    private static Double percent(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }
        return Math.round(numerator * 1000.0 / denominator) / 10.0;
    }

    private static Integer asInt(Object value, Integer fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return fallback;
    }

    private static Object firstNonNull(Object value, Object fallback) {
        return value != null ? value : fallback;
    }

    private static String truncate(String message) {
        if (message == null) {
            return "未知错误";
        }
        return message.length() > 900 ? message.substring(0, 900) : message;
    }
}
